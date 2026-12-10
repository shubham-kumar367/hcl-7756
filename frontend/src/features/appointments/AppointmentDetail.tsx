import { useQuery } from '@tanstack/react-query';
import { Card, Col, Container, ListGroup, Row, Table } from 'react-bootstrap';
import { Link, useParams } from 'react-router-dom';
import { appointmentApi } from '../../api/appointmentApi';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { useAuth } from '../../auth/useAuth';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { StatusBadge } from '../../components/StatusBadge';
import { formatCurrency } from '../../utils/currency';
import { formatSlotTime } from '../../utils/dateUtils';
import { StatusActions } from './StatusActions';

export function AppointmentDetail() {
  const { id } = useParams<{ id: string }>();
  const appointmentId = Number(id);
  const { user } = useAuth();

  const canViewHistory =
    user?.role === 'DOCTOR' || user?.role === 'RECEPTIONIST' || user?.role === 'ADMIN';

  const apptQuery = useQuery({
    queryKey: ['appointment', appointmentId],
    queryFn: () => appointmentApi.getById(appointmentId),
    enabled: Number.isFinite(appointmentId) && appointmentId > 0,
  });

  const historyQuery = useQuery({
    queryKey: ['appointment-history', appointmentId],
    queryFn: () => appointmentApi.getHistory(appointmentId),
    enabled: canViewHistory && Number.isFinite(appointmentId) && appointmentId > 0,
  });

  if (apptQuery.isLoading) {
    return <Loader label="Loading appointment..." />;
  }

  if (apptQuery.error || !apptQuery.data) {
    return (
      <Container className="py-4">
        <ErrorAlert
          message={extractApiErrorMessage(apptQuery.error, 'Failed to load appointment')}
        />
        <Link to="/appointments" className="btn btn-outline-secondary">
          Back to Appointments
        </Link>
      </Container>
    );
  }

  const appt = apptQuery.data;

  return (
    <Container className="py-4">
      <div className="mb-3">
        <Link to="/appointments" className="text-decoration-none small">
          &larr; Back to Appointments
        </Link>
      </div>

      <Row className="g-4">
        <Col lg={6}>
          <Card className="border-0 shadow-sm h-100">
            <Card.Header className="bg-white d-flex justify-content-between align-items-center">
              <span className="fw-bold">Appointment {appt.appointmentNo}</span>
              <StatusBadge status={appt.status} />
            </Card.Header>
            <ListGroup variant="flush">
              <ListGroup.Item>
                <strong>Date:</strong> {appt.slotStart.slice(0, 10)}
              </ListGroup.Item>
              <ListGroup.Item>
                <strong>Slot:</strong> {formatSlotTime(appt.slotStart)} –{' '}
                {formatSlotTime(appt.slotEnd)}
              </ListGroup.Item>
              <ListGroup.Item>
                <strong>Doctor ID:</strong> #{appt.doctorId}
              </ListGroup.Item>
              <ListGroup.Item>
                <strong>Patient ID:</strong> #{appt.patientId}
              </ListGroup.Item>
              <ListGroup.Item>
                <strong>Fee Snapshot:</strong> {formatCurrency(appt.feeSnapshot)}
              </ListGroup.Item>
              <ListGroup.Item>
                <strong>Reason:</strong> {appt.reason || '—'}
              </ListGroup.Item>
            </ListGroup>
            <Card.Body>
              <StatusActions appointment={appt} />
            </Card.Body>
          </Card>
        </Col>

        {canViewHistory && (
          <Col lg={6}>
            <Card className="border-0 shadow-sm h-100">
              <Card.Header className="bg-white fw-semibold">Status Audit History</Card.Header>
              <Card.Body className="p-0">
                {historyQuery.isLoading ? (
                  <Loader label="Loading history..." />
                ) : (
                  <Table size="sm" hover responsive className="mb-0 align-middle">
                    <thead className="table-light">
                      <tr>
                        <th>Transition</th>
                        <th>By User</th>
                        <th>Note</th>
                        <th>When</th>
                      </tr>
                    </thead>
                    <tbody>
                      {historyQuery.data?.map((h) => (
                        <tr key={h.id}>
                          <td>
                            {h.oldStatus ? `${h.oldStatus} → ` : ''}
                            <strong>{h.newStatus}</strong>
                          </td>
                          <td>#{h.changedBy}</td>
                          <td>{h.note || '—'}</td>
                          <td className="small text-muted">
                            {h.changedAt.replace('T', ' ').slice(0, 19)}
                          </td>
                        </tr>
                      ))}
                      {historyQuery.data?.length === 0 && (
                        <tr>
                          <td colSpan={4} className="text-center py-3 text-muted">
                            No history recorded.
                          </td>
                        </tr>
                      )}
                    </tbody>
                  </Table>
                )}
              </Card.Body>
            </Card>
          </Col>
        )}
      </Row>
    </Container>
  );
}
