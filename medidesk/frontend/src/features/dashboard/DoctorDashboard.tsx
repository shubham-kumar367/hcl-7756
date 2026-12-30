import { CalendarCheck, CheckCircle2, Clock } from 'lucide-react';
import { Card, Col, Row, Table } from 'react-bootstrap';
import { Link } from 'react-router-dom';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { DoctorRatingSummaryPanel } from '../../components/DoctorRatingSummaryPanel';
import { EmptyState } from '../../components/EmptyState';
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
          <Card className="md-kpi-card h-100">
            <Card.Body className="d-flex align-items-center gap-3 p-4">
              <span className="md-kpi-icon" aria-hidden="true">
                <CalendarCheck size={20} />
              </span>
              <div>
                <div className="text-muted small">Today&apos;s Appointments ({today})</div>
                <div className="fs-3 fw-bold lh-sm">{todayQuery.data?.totalElements ?? 0}</div>
              </div>
            </Card.Body>
          </Card>
        </Col>
        <Col md={4}>
          <Card className="md-kpi-card h-100">
            <Card.Body className="d-flex align-items-center gap-3 p-4">
              <span className="md-kpi-icon" aria-hidden="true">
                <Clock size={20} />
              </span>
              <div>
                <div className="text-muted small">Waiting (Checked In)</div>
                <div className="fs-3 fw-bold lh-sm text-warning">{checkedInCount}</div>
              </div>
            </Card.Body>
          </Card>
        </Col>
        <Col md={4}>
          <Card className="md-kpi-card h-100">
            <Card.Body className="d-flex align-items-center gap-3 p-4">
              <span className="md-kpi-icon" aria-hidden="true">
                <CheckCircle2 size={20} />
              </span>
              <div>
                <div className="text-muted small">Completed Today</div>
                <div className="fs-3 fw-bold lh-sm text-success">{completedCount}</div>
              </div>
            </Card.Body>
          </Card>
        </Col>
      </Row>

      <Card>
        <Card.Header className="d-flex justify-content-between align-items-center flex-wrap gap-2 py-3 px-4">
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
              <ErrorAlert
                message={extractApiErrorMessage(todayQuery.error)}
                onRetry={() => todayQuery.refetch()}
              />
            </div>
          )}
          {todayQuery.isLoading ? (
            <Loader variant="table" rows={4} label="Loading today's schedule..." />
          ) : (
            <>
              <div className="md-table-wrap">
                <Table hover className="md-table align-middle">
                  <thead>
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
                  </tbody>
                </Table>
              </div>
              {items.length === 0 && (
                <EmptyState
                  icon={<CalendarCheck size={24} />}
                  title={`No appointments for ${today}`}
                  message="Configure your availability windows or view upcoming visits."
                  action={
                    <Link to="/doctor/schedule" className="btn btn-outline-primary btn-sm">
                      Manage Schedule
                    </Link>
                  }
                />
              )}
            </>
          )}
        </Card.Body>
      </Card>

      {user.doctorProfile && (
        <DoctorRatingSummaryPanel
          doctorId={user.doctorProfile.doctorId}
          title="My Ratings & Patient Feedback"
        />
      )}
    </div>
  );
}
