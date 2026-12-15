import { CalendarClock } from 'lucide-react';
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
      <Container fluid="xl" className="py-4 px-3 px-lg-4">
        <Alert variant="warning">No doctor profile associated with this route.</Alert>
      </Container>
    );
  }

  return (
    <Container fluid="xl" className="py-4 px-3 px-lg-4">
      <div className="md-page-header">
        <div>
          <h1 className="h3 fw-bold mb-1">Schedule &amp; Leave Management</h1>
          <p className="text-muted small mb-0">
            Configure weekly consultation hours and leave blocks for Doctor #{resolvedDoctorId}
          </p>
        </div>
        <Link
          to={`/doctors/${resolvedDoctorId}/slots`}
          className="btn btn-outline-primary btn-sm d-inline-flex align-items-center gap-2"
        >
          <CalendarClock size={15} aria-hidden="true" />
          <span>Preview Generated Slots</span>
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
