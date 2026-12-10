import { useState } from 'react';
import { Button, Card, Col, Container, Form, Row, Table } from 'react-bootstrap';
import { Link } from 'react-router-dom';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { useAuth } from '../../auth/useAuth';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { Pagination } from '../../components/Pagination';
import { StatusBadge } from '../../components/StatusBadge';
import { useAppointments } from '../../hooks/useAppointments';
import { AppointmentStatus } from '../../types';
import { formatCurrency } from '../../utils/currency';
import { formatSlotTime } from '../../utils/dateUtils';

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

  const { data, isLoading, error } = useAppointments({ status, date, page, size: 10 });

  return (
    <Container className="py-4">
      <Row className="align-items-center mb-4 g-3">
        <Col md={5}>
          <h2 className="fw-bold mb-1">Appointments</h2>
          <p className="text-muted mb-0">
            {user?.role === 'PATIENT'
              ? 'Your booked clinic visits'
              : user?.role === 'DOCTOR'
                ? 'Your scheduled patient visits'
                : 'Clinic-wide appointment schedule'}
          </p>
        </Col>
        <Col md={3}>
          <Form.Select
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
        <Col md={3}>
          <Form.Control
            type="date"
            value={date}
            onChange={(e) => {
              setDate(e.target.value);
              setPage(0);
            }}
          />
        </Col>
        <Col md={1}>
          {(status || date) && (
            <Button
              variant="outline-secondary"
              className="w-100"
              onClick={() => {
                setStatus('');
                setDate('');
                setPage(0);
              }}
            >
              Reset
            </Button>
          )}
        </Col>
      </Row>

      {error && (
        <ErrorAlert message={extractApiErrorMessage(error, 'Failed to load appointments')} />
      )}

      {isLoading ? (
        <Loader label="Loading appointments..." />
      ) : (
        <Card className="border-0 shadow-sm">
          <Card.Body className="p-0">
            <Table responsive hover className="mb-0 align-middle">
              <thead className="table-light">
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
                      <Link
                        to={`/appointments/${appt.id}`}
                        className="btn btn-sm btn-outline-primary"
                      >
                        View
                      </Link>
                    </td>
                  </tr>
                ))}
                {data?.content.length === 0 && (
                  <tr>
                    <td colSpan={7} className="text-center py-4 text-muted">
                      No appointments found.
                    </td>
                  </tr>
                )}
              </tbody>
            </Table>
          </Card.Body>
        </Card>
      )}

      {data && <Pagination page={data.number} totalPages={data.totalPages} onPageChange={setPage} />}
    </Container>
  );
}
