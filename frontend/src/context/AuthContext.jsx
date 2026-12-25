import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { authApi } from '../api/authApi';

/**
 * AuthContext — the single source of truth for "who is logged in".
 *
 * On app start we call GET /api/auth/me: if the JSESSIONID cookie is still
 * valid the backend returns the user (session persists across refreshes);
 * a 401 simply means "nobody is logged in".
 *
 * There is NO token stored anywhere — authentication lives only in the
 * HttpOnly-ish session cookie managed by the browser + Spring session.
 */
const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true); // true until /me resolves

  // Restore session on first load (browser refresh / direct URL entry).
  useEffect(() => {
    authApi.me()
      .then(setUser)
      .catch(() => setUser(null)) // 401 = anonymous, not an error
      .finally(() => setLoading(false));
  }, []);

  const login = useCallback(async (email, password) => {
    const loggedIn = await authApi.login(email, password);
    setUser(loggedIn);
    return loggedIn;
  }, []);

  const register = useCallback(async (data) => {
    // Public registration always creates a CITIZEN account — the backend
    // decides the role; the request has no role field at all.
    const created = await authApi.register(data);
    return created;
  }, []);

  const logout = useCallback(async () => {
    try {
      await authApi.logout(); // invalidates the session server-side
    } finally {
      setUser(null); // clear local state regardless of the response
    }
  }, []);

  const value = {
    user,
    loading,
    isAuthenticated: !!user,
    login,
    register,
    logout,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside <AuthProvider>');
  return ctx;
}
