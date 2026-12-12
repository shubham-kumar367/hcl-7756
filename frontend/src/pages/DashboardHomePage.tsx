import { Container } from 'react-bootstrap';
import { useAuth } from '../auth/useAuth';
import { AdminDashboard } from '../features/dashboard/AdminDashboard';
import { DoctorDashboard } from '../features/dashboard/DoctorDashboard';
import { PatientDashboard } from '../features/dashboard/PatientDashboard';

export function DashboardHomePage() {
  const { user } = useAuth();

  if (!user) return null;

  return (
    <Container fluid="xl" className="py-4 px-3 px-lg-4">
      <div className="md-page-header">
        <div>
          <h1 className="h3 fw-bold mb-1">Welcome, {user.fullName}</h1>
          <p className="text-muted small mb-0 d-flex align-items-center gap-2 flex-wrap">
            <span>Signed in as</span>
            <span className="md-role-badge">{user.role}</span>
            <span>({user.email})</span>
          </p>
        </div>
      </div>

      {user.role === 'PATIENT' && <PatientDashboard user={user} />}
      {user.role === 'DOCTOR' && <DoctorDashboard user={user} />}
      {(user.role === 'ADMIN' || user.role === 'RECEPTIONIST') && <AdminDashboard user={user} />}
    </Container>
  );
}
