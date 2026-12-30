import { useState } from 'react';
import { CalendarX2, RotateCcw, Star } from 'lucide-react';
import { Button, Card, Col, Container, Form, Row, Table } from 'react-bootstrap';
import { Link } from 'react-router-dom';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { useAuth } from '../../auth/useAuth';
import { EmptyState } from '../../components/EmptyState';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { Pagination } from '../../components/Pagination';
import { StatusBadge } from '../../components/StatusBadge';
import { useAppointments } from '../../hooks/useAppointments';
import { Appointment, AppointmentStatus } from '../../types';
import { formatCurrency } from '../../utils/currency';
import { formatSlotTime } from '../../utils/dateUtils';
import { FeedbackModal } from './FeedbackModal';

const ALL_STATUSES: AppointmentStatus[] = [
  'BOOKED',
  'CONFIRMED',
  'CHECKED_IN',
  'COMPLETED',
  'CANCELLED',
  'NO_SHOW',
];

export function AppointmentList() {
  const { user } = useAuth();
  const [status, setStatus] = useState<AppointmentStatus | ''>('');
  const [date, setDate] = useState('');
  const [page, setPage] = useState(0);
  const [ratingTarget, setRatingTarget] = useState<Appointment | null>(null);

  const { data, isLoading, error, refetch } = useAppointments({ status, date, page, size: 10 });

  const resetFilters = () => {
    setStatus('');
    setDate('');
    setPage(0);
  };

  return (
    <Container fluid="xl" className="py-4 px-3 px-lg-4">
      <div className="md-page-header">
        <div>
          <h1 className="h3 fw-bold mb-1">Appointments</h1>
          <p className="text-muted small mb-0">
            {user?.role === 'PATIENT'
              ? 'Your booked clinic visits'
              : user?.role === 'DOCTOR'
                ? 'Your scheduled patient visits'
                : 'Clinic-wide appointment schedule'}
          </p>
        </div>
        {(user?.role === 'PATIENT' ||
          user?.role === 'RECEPTIONIST' ||
          user?.role === 'ADMIN') && (
          <Link to="/doctors" className="btn btn-primary btn-sm">
            Book Appointment
          </Link>
        )}
      </div>

      <Card className="mb-4">
        <Card.Body className="p-3">
          <Row className="g-3 align-items-end">
            <Col sm={6} md={4}>
              <Form.Label htmlFor="apptStatusFilter" className="small fw-semibold mb-1">
                Status
              </Form.Label>
              <Form.Select
                id="apptStatusFilter"
                value={status}
                onChange={(e) => {
                  setStatus(e.target.value as AppointmentStatus | '');
                  setPage(0);
                }}
              >
                <option value="">All Statuses</option>
                {ALL_STATUSES.map((s) => (
                  <option key={s} value={s}>
                    {s.replace('_', ' ')}
                  </option>
                ))}
              </Form.Select>
            </Col>
            <Col sm={6} md={4}>
              <Form.Label htmlFor="apptDateFilter" className="small fw-semibold mb-1">
                Appointment Date
              </Form.Label>
              <Form.Control
                id="apptDateFilter"
                type="date"
                value={date}
                onChange={(e) => {
                  setDate(e.target.value);
                  setPage(0);
                }}
              />
            </Col>
            <Col md={4} className="d-flex justify-content-md-end">
              {(status || date) && (
                <Button
                  variant="outline-secondary"
                  size="sm"
                  onClick={resetFilters}
                  className="d-inline-flex align-items-center gap-1"
                >
                  <RotateCcw size={14} aria-hidden="true" />
                  <span>Reset Filters</span>
                </Button>
              )}
            </Col>
          </Row>
        </Card.Body>
      </Card>

      {error && (
        <ErrorAlert
          message={extractApiErrorMessage(error, 'Failed to load appointments')}
          onRetry={() => refetch()}
        />
      )}

      {isLoading ? (
        <Card>
          <Loader variant="table" rows={5} label="Loading appointments..." />
        </Card>
      ) : (
        <Card>
          <Card.Body className="p-0">
            <div className="md-table-wrap">
              <Table hover className="md-table align-middle">
                <thead>
                  <tr>
                    <th>Appt #</th>
                    <th>Date &amp; Time</th>
                    <th>Doctor ID</th>
                    <th>Patient ID</th>
                    <th>Fee</th>
                    <th>Status</th>
                    <th className="text-end">Details</th>
                  </tr>
                </thead>
                <tbody>
                  {data?.content.map((appt) => (
                    <tr key={appt.id}>
                      <td className="fw-semibold">{appt.appointmentNo}</td>
                      <td>
                        {appt.slotStart.slice(0, 10)} · {formatSlotTime(appt.slotStart)} –{' '}
                        {formatSlotTime(appt.slotEnd)}
                      </td>
                      <td>Doctor #{appt.doctorId}</td>
                      <td>Patient #{appt.patientId}</td>
                      <td>{formatCurrency(appt.feeSnapshot)}</td>
                      <td>
                        <StatusBadge status={appt.status} />
                      </td>
                      <td className="text-end">
                        <div className="d-inline-flex flex-wrap justify-content-end gap-2">
                          {appt.canGiveFeedback && (
                            <Button
                              size="sm"
                              variant="outline-warning"
                              className="d-inline-flex align-items-center gap-1"
                              onClick={() => setRatingTarget(appt)}
                            >
                              <Star size={14} aria-hidden="true" />
                              <span>Rate your visit</span>
                            </Button>
                          )}
                          {appt.feedbackSubmitted && (
                            <span className="md-status-badge md-status-completed">Rated</span>
                          )}
                          <Link
                            to={`/appointments/${appt.id}`}
                            className="btn btn-sm btn-outline-primary"
                          >
                            View
                          </Link>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </Table>
            </div>
            {data?.content.length === 0 && (
              <EmptyState
                icon={<CalendarX2 size={24} />}
                title="No appointments found"
                message={
                  status || date
                    ? 'No visits matched your active filters.'
                    : 'No appointments are scheduled yet.'
                }
                action={
                  status || date ? (
                    <Button variant="outline-primary" size="sm" onClick={resetFilters}>
                      Reset Filters
                    </Button>
                  ) : (
                    <Link to="/doctors" className="btn btn-primary btn-sm">
                      Browse Doctors
                    </Link>
                  )
                }
              />
            )}
          </Card.Body>
        </Card>
      )}

      {data && <Pagination page={data.number} totalPages={data.totalPages} onPageChange={setPage} />}

      {ratingTarget && (
        <FeedbackModal
          show={Boolean(ratingTarget)}
          appointmentId={ratingTarget.id}
          appointmentNo={ratingTarget.appointmentNo}
          onClose={() => setRatingTarget(null)}
        />
      )}
    </Container>
  );
}
