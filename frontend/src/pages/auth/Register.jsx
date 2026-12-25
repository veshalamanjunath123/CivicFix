import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { Alert } from '../../components/common/Feedback';
import { LifeBuoy } from 'lucide-react';

/**
 * Citizen self-registration.
 * NOTE: the request contains NO role field — the backend always creates a
 * CITIZEN account. Admin/staff accounts are created only by an admin.
 */
export default function Register() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({ name: '', email: '', phone: '', password: '', confirm: '' });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    if (form.password !== form.confirm) {
      setError('Passwords do not match');
      return;
    }
    if (form.password.length < 8) {
      setError('Password must be at least 8 characters');
      return;
    }
    setBusy(true);
    try {
      await register({ name: form.name, email: form.email, phone: form.phone, password: form.password });
      navigate('/login', { state: { registered: true } });
    } catch (err) {
      setError(err.message || 'Registration failed');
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
          <p>Citizen Registration</p>
        </div>
        <h2>Create account</h2>
        {error && <Alert>{error}</Alert>}
        <form onSubmit={handleSubmit}>
          <label>Full name
            <input required maxLength={120} value={form.name} onChange={set('name')} />
          </label>
          <label>Email
            <input type="email" required value={form.email} onChange={set('email')} />
          </label>
          <label>Phone (optional)
            <input maxLength={20} value={form.phone} onChange={set('phone')} />
          </label>
          <label>Password (min 8 characters)
            <input type="password" required minLength={8} autoComplete="new-password"
                   value={form.password} onChange={set('password')} />
          </label>
          <label>Confirm password
            <input type="password" required autoComplete="new-password"
                   value={form.confirm} onChange={set('confirm')} />
          </label>
          <button className="btn btn-primary btn-block" disabled={busy}>
            {busy ? 'Creating…' : 'Register'}
          </button>
        </form>
        <p className="auth-switch">
          Already registered? <Link to="/login">Sign in</Link>
        </p>
      </div>
    </div>
  );
}
