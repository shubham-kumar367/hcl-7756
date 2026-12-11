import { Card, Col, Row, Table } from 'react-bootstrap';
import { Link } from 'react-router-dom';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { StatusBadge } from '../../components/StatusBadge';
import { useAppointments } from '../../hooks/useAppointments';
import { UserProfile } from '../../types';
import { formatCurrency } from '../../utils/currency';
import { formatSlotTime, todayIsoDate } from '../../utils/dateUtils';

export function DoctorDashboard({ user }: { user: UserProfile }) {
  const today = todayIsoDate();
  const todayQuery = useAppointments({ date: today, page: 0, size: 25 });

  const items = todayQuery.data?.content ?? [];
  const checkedInCount = items.filter((a) => a.status === 'CHECKED_IN').length;
  const completedCount = items.filter((a) => a.status === 'COMPLETED').length;

  return (
    <div className="d-flex flex-column gap-4">
      <Row className="g-3">
        <Col md={4}>
          <Card className="border-0 shadow-sm">
            <Card.Body>
              <div className="text-muted small">Today&apos;s Appointments ({today})</div>
              <div className="fs-3 fw-bold">{todayQuery.data?.totalElements ?? 0}</div>
            </Card.Body>
          </Card>
        </Col>
        <Col md={4}>
          <Card className="border-0 shadow-sm">
            <Card.Body>
              <div className="text-muted small">Waiting (Checked In)</div>
              <div className="fs-3 fw-bold text-warning">{checkedInCount}</div>
            </Card.Body>
          </Card>
        </Col>
        <Col md={4}>
          <Card className="border-0 shadow-sm">
            <Card.Body>
              <div className="text-muted small">Completed Today</div>
              <div className="fs-3 fw-bold text-success">{completedCount}</div>
            </Card.Body>
          </Card>
        </Col>
      </Row>

      <Card className="border-0 shadow-sm">
        <Card.Header className="bg-white d-flex justify-content-between align-items-center flex-wrap gap-2">
          <div>
            <span className="fw-semibold">Today&apos;s Schedule</span>
            {user.doctorProfile && (
              <span className="text-muted small ms-2">
                ({user.doctorProfile.specialization} · Fee{' '}
                {formatCurrency(user.doctorProfile.consultationFee)})
              </span>
            )}
          </div>
          <div className="d-flex gap-2">
            <Link to="/doctor/schedule" className="btn btn-sm btn-outline-secondary">
              Availability &amp; Leaves
            </Link>
            <Link to="/appointments" className="btn btn-sm btn-outline-primary">
              All Appointments
            </Link>
          </div>
        </Card.Header>
        <Card.Body className="p-0">
          {todayQuery.error && (
            <div className="p-3">
              <ErrorAlert message={extractApiErrorMessage(todayQuery.error)} />
            </div>
          )}
          {todayQuery.isLoading ? (
            <Loader label="Loading today's schedule..." />
          ) : (
            <Table hover responsive className="mb-0 align-middle">
              <thead className="table-light">
                <tr>
                  <th>Appt #</th>
                  <th>Time</th>
                  <th>Patient ID</th>
                  <th>Reason</th>
                  <th>Status</th>
                  <th className="text-end">Action</th>
                </tr>
              </thead>
              <tbody>
                {items.map((appt) => (
                  <tr key={appt.id}>
                    <td className="fw-semibold">{appt.appointmentNo}</td>
                    <td>
                      {formatSlotTime(appt.slotStart)} – {formatSlotTime(appt.slotEnd)}
                    </td>
                    <td>Patient #{appt.patientId}</td>
                    <td>{appt.reason || '—'}</td>
                    <td>
                      <StatusBadge status={appt.status} />
                    </td>
                    <td className="text-end">
                      <Link
                        to={`/appointments/${appt.id}`}
                        className="btn btn-sm btn-outline-primary"
                      >
                        Open
                      </Link>
                    </td>
                  </tr>
                ))}
                {items.length === 0 && (
                  <tr>
                    <td colSpan={6} className="text-center py-4 text-muted">
                      No appointments scheduled for today ({today}).
                    </td>
                  </tr>
                )}
              </tbody>
            </Table>
          )}
        </Card.Body>
      </Card>
    </div>
  );
}
