import { Badge, Card, Col, Container, ListGroup, Row } from 'react-bootstrap';
import { Link } from 'react-router-dom';
import { useAuth } from '../auth/useAuth';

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

      <Row className="g-4">
        <Col md={6}>
          <Card className="shadow-sm border-0 h-100">
            <Card.Header className="bg-white fw-semibold">Account Profile</Card.Header>
            <ListGroup variant="flush">
              <ListGroup.Item>
                <strong>User ID:</strong> {user.id}
              </ListGroup.Item>
              <ListGroup.Item>
                <strong>Phone:</strong> {user.phone || 'Not provided'}
              </ListGroup.Item>
              <ListGroup.Item>
                <strong>Status:</strong> {user.active ? 'Active' : 'Inactive'}
              </ListGroup.Item>
              {user.patientProfile && (
                <>
                  <ListGroup.Item>
                    <strong>Patient ID:</strong> {user.patientProfile.patientId}
                  </ListGroup.Item>
                  <ListGroup.Item>
                    <strong>Date of Birth:</strong> {user.patientProfile.dateOfBirth}
                  </ListGroup.Item>
                  <ListGroup.Item>
                    <strong>Gender:</strong> {user.patientProfile.gender}
                  </ListGroup.Item>
                </>
              )}
              {user.doctorProfile && (
                <>
                  <ListGroup.Item>
                    <strong>Doctor ID:</strong> {user.doctorProfile.doctorId}
                  </ListGroup.Item>
                  <ListGroup.Item>
                    <strong>Specialization:</strong> {user.doctorProfile.specialization}
                  </ListGroup.Item>
                  <ListGroup.Item>
                    <strong>Consultation Fee:</strong> INR {user.doctorProfile.consultationFee}
                  </ListGroup.Item>
                </>
              )}
            </ListGroup>
          </Card>
        </Col>

        <Col md={6}>
          <Card className="shadow-sm border-0 h-100">
            <Card.Header className="bg-white fw-semibold">Quick Actions</Card.Header>
            <Card.Body className="d-flex flex-column gap-2">
              <Link to="/doctors" className="btn btn-outline-primary">
                Search Doctors &amp; Book Slots
              </Link>
              <Link to="/appointments" className="btn btn-outline-success">
                View Appointments
              </Link>
              <Link to="/invoices" className="btn btn-outline-info">
                View Invoices &amp; Payments
              </Link>
              {user.role === 'DOCTOR' && (
                <Link to="/doctor/schedule" className="btn btn-outline-secondary">
                  Manage Weekly Availability &amp; Leaves
                </Link>
              )}
              {user.role === 'ADMIN' && (
                <Link to="/admin/doctors" className="btn btn-outline-dark">
                  Manage Doctors &amp; Consultation Fees
                </Link>
              )}
            </Card.Body>
          </Card>
        </Col>
      </Row>
    </Container>
  );
}
