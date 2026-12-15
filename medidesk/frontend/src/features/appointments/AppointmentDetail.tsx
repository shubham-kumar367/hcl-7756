import { useQuery } from '@tanstack/react-query';
import { ArrowLeft, History } from 'lucide-react';
import { Card, Col, Container, ListGroup, Row, Table } from 'react-bootstrap';
import { Link, useParams } from 'react-router-dom';
import { appointmentApi } from '../../api/appointmentApi';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { useAuth } from '../../auth/useAuth';
import { EmptyState } from '../../components/EmptyState';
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
    return (
      <Container fluid="xl" className="py-4 px-3 px-lg-4">
        <Loader variant="cards" rows={2} label="Loading appointment..." />
      </Container>
    );
  }

  if (apptQuery.error || !apptQuery.data) {
    return (
      <Container fluid="xl" className="py-4 px-3 px-lg-4">
        <ErrorAlert
          message={extractApiErrorMessage(apptQuery.error, 'Failed to load appointment')}
          onRetry={() => apptQuery.refetch()}
        />
        <Link to="/appointments" className="btn btn-outline-secondary btn-sm">
          Back to Appointments
        </Link>
      </Container>
    );
  }

  const appt = apptQuery.data;

  return (
    <Container fluid="xl" className="py-4 px-3 px-lg-4">
      <div className="mb-3">
        <Link
          to="/appointments"
          className="text-decoration-none small d-inline-flex align-items-center gap-1"
        >
          <ArrowLeft size={14} aria-hidden="true" />
          <span>Back to Appointments</span>
        </Link>
      </div>

      <Row className="g-4">
        <Col lg={6}>
          <Card className="h-100">
            <Card.Header className="d-flex justify-content-between align-items-center py-3 px-4">
              <h1 className="h5 fw-bold mb-0">Appointment {appt.appointmentNo}</h1>
              <StatusBadge status={appt.status} />
            </Card.Header>
            <ListGroup variant="flush">
              <ListGroup.Item className="px-4 py-3">
                <strong>Date:</strong> {appt.slotStart.slice(0, 10)}
              </ListGroup.Item>
              <ListGroup.Item className="px-4 py-3">
                <strong>Slot:</strong> {formatSlotTime(appt.slotStart)} –{' '}
                {formatSlotTime(appt.slotEnd)}
              </ListGroup.Item>
              <ListGroup.Item className="px-4 py-3">
                <strong>Doctor ID:</strong> #{appt.doctorId}
              </ListGroup.Item>
              <ListGroup.Item className="px-4 py-3">
                <strong>Patient ID:</strong> #{appt.patientId}
              </ListGroup.Item>
              <ListGroup.Item className="px-4 py-3">
                <strong>Fee Snapshot:</strong> {formatCurrency(appt.feeSnapshot)}
              </ListGroup.Item>
              <ListGroup.Item className="px-4 py-3">
                <strong>Reason:</strong> {appt.reason || '—'}
              </ListGroup.Item>
            </ListGroup>
            <Card.Body className="p-4">
              <StatusActions appointment={appt} />
            </Card.Body>
          </Card>
        </Col>

        {canViewHistory && (
          <Col lg={6}>
            <Card className="h-100">
              <Card.Header className="fw-semibold py-3 px-4 d-flex align-items-center gap-2">
                <History size={16} aria-hidden="true" />
                <span>Status Audit History</span>
              </Card.Header>
              <Card.Body className="p-0">
                {historyQuery.isLoading ? (
                  <Loader variant="table" rows={3} label="Loading history..." />
                ) : (
                  <>
                    <div className="md-table-wrap">
                      <Table size="sm" hover className="md-table align-middle">
                        <thead>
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
                        </tbody>
                      </Table>
                    </div>
                    {historyQuery.data?.length === 0 && (
                      <EmptyState
                        icon={<History size={22} />}
                        title="No status transitions yet"
                        message="Changes to this appointment status will be audited here."
                      />
                    )}
                  </>
                )}
              </Card.Body>
            </Card>
          </Col>
        )}
      </Row>
    </Container>
  );
}
