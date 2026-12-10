import { Alert, Col, Container, Row } from 'react-bootstrap';
import { Link, useParams } from 'react-router-dom';
import { useAuth } from '../auth/useAuth';
import { AvailabilityEditor } from '../features/doctor/AvailabilityEditor';
import { LeaveManager } from '../features/doctor/LeaveManager';

export function DoctorSchedulePage() {
  const { doctorId: paramDoctorId } = useParams<{ doctorId: string }>();
  const { user } = useAuth();

  const resolvedDoctorId = paramDoctorId
    ? Number(paramDoctorId)
    : user?.doctorProfile?.doctorId;

  if (!resolvedDoctorId || !Number.isFinite(resolvedDoctorId)) {
    return (
      <Container className="py-4">
        <Alert variant="warning">No doctor profile associated with this route.</Alert>
      </Container>
    );
  }

  return (
    <Container className="py-4">
      <div className="d-flex justify-content-between align-items-center mb-4 flex-wrap gap-2">
        <div>
          <h2 className="fw-bold mb-1">Schedule &amp; Leave Management</h2>
          <p className="text-muted mb-0">Doctor ID #{resolvedDoctorId}</p>
        </div>
        <Link to={`/doctors/${resolvedDoctorId}/slots`} className="btn btn-outline-primary btn-sm">
          Preview Generated Slots
        </Link>
      </div>

      <Row className="g-4">
        <Col lg={7}>
          <AvailabilityEditor doctorId={resolvedDoctorId} />
        </Col>
        <Col lg={5}>
          <LeaveManager doctorId={resolvedDoctorId} />
        </Col>
      </Row>
    </Container>
  );
}
