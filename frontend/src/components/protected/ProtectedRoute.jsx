import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';

/**
 * Route guards.
 *
 * ProtectedRoute: requires ANY logged-in user. While AuthContext is still
 * checking /api/auth/me on first load we show a loader instead of flashing
 * the login page. Anonymous users are redirected to /login (the page they
 * wanted is preserved in ?next=... so we can send them back after login).
 *
 * RoleRoute: additionally requires user.role to be one of `roles`.
 * A logged-in user with the wrong role sees /unauthorized — a real 403 page.
 * (The backend enforces the same rules; this is only UX.)
 */
export function ProtectedRoute() {
  const { user, loading } = useAuth();
  const location = useLocation();

  if (loading) return <div className="page-loader">Loading…</div>;
  if (!user) {
    return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  }
  return <Outlet />;
}

export function RoleRoute({ roles }) {
  const { user, loading } = useAuth();

  if (loading) return <div className="page-loader">Loading…</div>;
  if (!user) return <Navigate to="/login" replace />;
  if (!roles.includes(user.role)) return <Navigate to="/unauthorized" replace />;
  return <Outlet />;
}
