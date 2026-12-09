import { Badge, Card, Col, Container, ListGroup, Row } from 'react-bootstrap';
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
            <Card.Header className="bg-white fw-semibold">Role Workspace</Card.Header>
            <Card.Body>
              <p className="text-muted mb-2">
                Phase 1 Foundation is active. Upcoming modules for your role ({user.role}):
              </p>
              <ul className="mb-0">
                {user.role === 'PATIENT' && (
                  <>
                    <li>Doctor search and real-time slot picker</li>
                    <li>Appointment booking, reschedule, and cancellation</li>
                    <li>Invoice viewing</li>
                  </>
                )}
                {user.role === 'RECEPTIONIST' && (
                  <>
                    <li>Walk-in / phone appointment booking for patients</li>
                    <li>Check-in and daily clinic summary</li>
                    <li>Invoice payment recording and discounts</li>
                  </>
                )}
                {user.role === 'DOCTOR' && (
                  <>
                    <li>Weekly availability and leave management</li>
                    <li>Today&apos;s patient schedule and visit completion</li>
                  </>
                )}
                {user.role === 'ADMIN' && (
                  <>
                    <li>Doctor onboarding and fee management</li>
                    <li>Clinic revenue and no-show analytics</li>
                  </>
                )}
              </ul>
            </Card.Body>
          </Card>
        </Col>
      </Row>
    </Container>
  );
}
