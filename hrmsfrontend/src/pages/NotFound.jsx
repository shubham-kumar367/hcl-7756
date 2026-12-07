import { Link, Navigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext.jsx';

export default function NotFound() {
  const { user } = useAuth();
  if (!user) return <Navigate to="/login" replace />;
  return (
    <div className="auth">
      <div className="auth-card">
        <h1>Page not found</h1>
        <p className="muted">The address does not match any page in HRMS.</p>
        <Link className="btn" to="/dashboard">Go to dashboard</Link>
      </div>
    </div>
  );
}
