import axios from 'axios';

/**
 * Central Axios instance for the whole app.
 *
 * SESSION AUTH (no JWT, no tokens in localStorage):
 *  - The browser stores the JSESSIONID cookie automatically.
 *  - withCredentials: true makes the browser attach that cookie to every
 *    request, including cross-origin ones during development.
 *
 * CSRF (Spring Security CookieCsrfTokenRepository):
 *  - The backend sets a readable "XSRF-TOKEN" cookie.
 *  - For state-changing requests (POST/PUT/PATCH/DELETE) the client must
 *    send the SAME value back in the "X-XSRF-TOKEN" header.
 *  - Axios can do this automatically, but we do it explicitly in the request
 *    interceptor below so the behaviour is obvious and easy to debug.
 */
const api = axios.create({
  // In development Vite proxies /api -> http://localhost:8080 (see vite.config.js),
  // so a relative base URL keeps cookies first-party. Set VITE_API_URL to call
  // a backend on another origin directly.
  baseURL: import.meta.env.VITE_API_URL || '',
  withCredentials: true,
  headers: { 'Content-Type': 'application/json' },
});

/** Reads a cookie value by name (document.cookie is a "a=1; b=2" string). */
function getCookie(name) {
  const match = document.cookie.match(new RegExp('(^| )' + name + '=([^;]+)'));
  return match ? decodeURIComponent(match[2]) : null;
}

// Request interceptor: attach the CSRF token to every mutating request.
api.interceptors.request.use((config) => {
  const method = (config.method || 'get').toLowerCase();
  if (['post', 'put', 'patch', 'delete'].includes(method)) {
    const token = getCookie('XSRF-TOKEN');
    if (token) {
      config.headers['X-XSRF-TOKEN'] = token;
    }
  }
  return config;
});

// Response interceptor: normalize API errors into a friendly Error object.
// Spring returns { status, message, fieldErrors?, timestamp } on errors.
api.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status;
    const data = error.response?.data;
    let message = 'Something went wrong. Please try again.';

    if (status === 400) {
      // Validation errors may include per-field details.
      if (data?.fieldErrors?.length) {
        message = data.fieldErrors.map((f) => `${f.field}: ${f.message}`).join('; ');
      } else {
        message = data?.message || 'Invalid request. Please check your input.';
      }
    } else if (status === 401) {
      message = data?.message || 'Please log in to continue.';
    } else if (status === 403) {
      message = data?.message || 'You do not have permission to perform this action.';
    } else if (status === 404) {
      message = data?.message || 'The requested resource was not found.';
    } else if (status === 409) {
      message = data?.message || 'This action conflicts with the current state.';
    } else if (status >= 500) {
      message = 'Server error. Please try again later.';
    }

    const friendly = new Error(message);
    friendly.status = status;
    friendly.data = data;
    return Promise.reject(friendly);
  }
);

export default api;
