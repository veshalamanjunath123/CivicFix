import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import {
  LayoutDashboard, FilePlus2, ClipboardList, Building2, Users,
  UserCog, LifeBuoy, LogOut, Menu, X,
} from 'lucide-react';
import { useState } from 'react';

/**
 * App shell: sidebar navigation + top bar, shared by all three roles.
 * Menu items are filtered by the logged-in user's role — citizens never see
 * admin links (the backend would reject them anyway; this is just UX).
 */

const NAV_BY_ROLE = {
  CITIZEN: [
    { to: '/citizen', label: 'Dashboard', icon: LayoutDashboard, end: true },
    { to: '/citizen/new', label: 'Report Issue', icon: FilePlus2 },
    { to: '/citizen/complaints', label: 'My Complaints', icon: ClipboardList },
  ],
  STAFF: [
    { to: '/staff', label: 'Dashboard', icon: LayoutDashboard, end: true },
    { to: '/staff/assignments', label: 'Assignments', icon: ClipboardList },
  ],
  ADMIN: [
    { to: '/admin', label: 'Dashboard', icon: LayoutDashboard, end: true },
    { to: '/admin/complaints', label: 'Complaints', icon: ClipboardList },
    { to: '/admin/departments', label: 'Departments', icon: Building2 },
    { to: '/admin/staff', label: 'Staff', icon: UserCog },
    { to: '/admin/citizens', label: 'Citizens', icon: Users },
  ],
};

const ROLE_HOME = { CITIZEN: '/citizen', STAFF: '/staff', ADMIN: '/admin' };

export default function Layout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [menuOpen, setMenuOpen] = useState(false);

  const navItems = NAV_BY_ROLE[user?.role] || [];

  const handleLogout = async () => {
    await logout();          // POST /api/auth/logout -> session invalidated
    navigate('/login', { replace: true });
  };

  return (
    <div className="app-shell">
      {/* Mobile top bar with hamburger */}
      <header className="topbar">
        <button className="icon-btn" onClick={() => setMenuOpen(!menuOpen)} aria-label="Menu">
          {menuOpen ? <X size={22} /> : <Menu size={22} />}
        </button>
        <div className="topbar-brand">
          <LifeBuoy size={20} />
          <span>CivicFix</span>
        </div>
        <div className="topbar-user">
          <span className="topbar-name">{user?.name}</span>
          <span className={`role-chip role-${user?.role}`}>{user?.role}</span>
        </div>
      </header>

      <div className="app-body">
        <aside className={`sidebar ${menuOpen ? 'open' : ''}`}>
          <div className="sidebar-brand">
            <LifeBuoy size={26} />
            <div>
              <strong>CivicFix</strong>
              <small>Civic Issue Management</small>
            </div>
          </div>
          <nav>
            {navItems.map(({ to, label, icon: Icon, end }) => (
              <NavLink
                key={to}
                to={to}
                end={end}
                className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}
                onClick={() => setMenuOpen(false)}
              >
                <Icon size={18} />
                <span>{label}</span>
              </NavLink>
            ))}
          </nav>
          <button className="nav-item logout-btn" onClick={handleLogout}>
            <LogOut size={18} />
            <span>Logout</span>
          </button>
        </aside>

        {menuOpen && <div className="sidebar-overlay" onClick={() => setMenuOpen(false)} />}

        <main className="app-main">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
