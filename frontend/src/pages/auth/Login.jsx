import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { Alert } from '../../components/common/Feedback';
import { LifeBuoy } from 'lucide-react';

export default function Login() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState({ email: '', password: '' });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const redirectTo = location.state?.from || null;

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const user = await login(form.email, form.password);
      // Send the user to the page they originally wanted, or their home.
      const home = { CITIZEN: '/citizen', STAFF: '/staff', ADMIN: '/admin' }[user.role] || '/';
      navigate(redirectTo || home, { replace: true });
    } catch (err) {
      // 401 -> wrong credentials; other errors show their own message.
      setError(err.message || 'Login failed');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="auth-page">
      <div className="auth-card">
        <div className="auth-brand">
          <LifeBuoy size={40} />
          <h1>CivicFix</h1>
          <p>Civic Issue Reporting &amp; Resolution</p>
        </div>
        <h2>Sign in</h2>
        {error && <Alert>{error}</Alert>}
        <form onSubmit={handleSubmit}>
          <label>
            Email
            <input
              type="email" required autoComplete="email"
              value={form.email}
              onChange={(e) => setForm({ ...form, email: e.target.value })}
            />
          </label>
          <label>
            Password
            <input
              type="password" required autoComplete="current-password"
              value={form.password}
              onChange={(e) => setForm({ ...form, password: e.target.value })}
            />
          </label>
          <button className="btn btn-primary btn-block" disabled={busy}>
            {busy ? 'Signing in…' : 'Sign in'}
          </button>
        </form>
        <p className="auth-switch">
          New citizen? <Link to="/register">Create an account</Link>
        </p>
      </div>
    </div>
  );
}
