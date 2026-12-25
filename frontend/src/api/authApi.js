import api from './axiosConfig';

/**
 * Authentication API — session-based (JSESSIONID cookie, no JWT).
 * Endpoints implemented by AuthController:
 *   POST /api/auth/register  -> 201 UserResponse   (always creates CITIZEN)
 *   POST /api/auth/login     -> 200 UserResponse   (sets session cookie)
 *   POST /api/auth/logout    -> 200                (invalidates session)
 *   GET  /api/auth/me        -> 200 UserResponse   (401 when anonymous)
 *
 * UserResponse shape: { id, name, email, phone, role, departmentId, isActive }
 */
export const authApi = {
  register: (data) => api.post('/api/auth/register', data).then((r) => r.data),

  login: (email, password) =>
    api.post('/api/auth/login', { email, password }).then((r) => r.data),

  logout: () => api.post('/api/auth/logout').then((r) => r.data),

  // Used on app start to restore the session after a browser refresh.
  // Throws a 401 error when nobody is logged in — callers treat that as
  // "anonymous", not as a failure.
  me: () => api.get('/api/auth/me').then((r) => r.data),
};
