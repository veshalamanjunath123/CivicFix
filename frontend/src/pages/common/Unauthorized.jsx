import { Link } from 'react-router-dom';
import { ShieldAlert } from 'lucide-react';

export default function Unauthorized() {
  return (
    <div className="auth-page">
      <div className="auth-card text-center">
        <ShieldAlert size={48} className="text-danger" />
        <h1>403 — Access denied</h1>
        <p className="muted">Your account does not have permission to view this page.</p>
        <Link to="/" className="btn btn-primary">Go home</Link>
      </div>
    </div>
  );
}
