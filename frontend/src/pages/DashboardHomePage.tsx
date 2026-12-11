import { Badge, Col, Container, Row } from 'react-bootstrap';
import { useAuth } from '../auth/useAuth';
import { AdminDashboard } from '../features/dashboard/AdminDashboard';
import { DoctorDashboard } from '../features/dashboard/DoctorDashboard';
import { PatientDashboard } from '../features/dashboard/PatientDashboard';

export function DashboardHomePage() {
  const { user } = useAuth();

  if (!user) return null;

  return (
    <Container className="py-4">
      <Row className="mb-4">
        <Col>
          <h2 className="fw-bold mb-1">Welcome, {user.fullName}</h2>
          <p className="text-muted mb-0">
            Signed in as <Badge bg="primary">{user.role}</Badge> ({user.email})
          </p>
        </Col>
      </Row>

      {user.role === 'PATIENT' && <PatientDashboard user={user} />}
      {user.role === 'DOCTOR' && <DoctorDashboard user={user} />}
      {(user.role === 'ADMIN' || user.role === 'RECEPTIONIST') && <AdminDashboard user={user} />}
    </Container>
  );
}
