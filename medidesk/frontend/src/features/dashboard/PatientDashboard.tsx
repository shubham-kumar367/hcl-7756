import { useQuery } from '@tanstack/react-query';
import { CalendarCheck, CalendarPlus, Receipt, User } from 'lucide-react';
import { Alert, Card, Col, ListGroup, Row, Table } from 'react-bootstrap';
import { Link } from 'react-router-dom';
import { billingApi } from '../../api/billingApi';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { EmptyState } from '../../components/EmptyState';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { StatusBadge } from '../../components/StatusBadge';
import { useAppointments } from '../../hooks/useAppointments';
import { UserProfile } from '../../types';
import { formatCurrency } from '../../utils/currency';
import { formatSlotTime } from '../../utils/dateUtils';

export function PatientDashboard({ user }: { user: UserProfile }) {
  const appointmentsQuery = useAppointments({ page: 0, size: 5 });
  const invoicesQuery = useQuery({
    queryKey: ['patient-dashboard-invoices'],
    queryFn: () => billingApi.listInvoices({ page: 0, size: 5 }),
  });

  const pendingInvoices =
    invoicesQuery.data?.content.filter((inv) => inv.status === 'PENDING') ?? [];
  const totalAppointments = appointmentsQuery.data?.totalElements ?? 0;

  return (
    <div className="d-flex flex-column gap-4">
      {pendingInvoices.length > 0 && (
        <Alert
          variant="warning"
          className="mb-0 d-flex justify-content-between align-items-center flex-wrap gap-2"
        >
          <div>
            You have <strong>{pendingInvoices.length}</strong> pending invoice(s) awaiting payment at
            the clinic desk.
          </div>
          <Link to="/invoices" className="btn btn-sm btn-warning">
            View Invoices
          </Link>
        </Alert>
      )}

      <Row className="g-3">
        <Col sm={6} lg={4}>
          <Card className="md-kpi-card h-100">
            <Card.Body className="d-flex align-items-center gap-3 p-4">
              <span className="md-kpi-icon" aria-hidden="true">
                <CalendarCheck size={20} />
              </span>
              <div>
                <div className="text-muted small">Total Appointments</div>
                <div className="fs-3 fw-bold lh-sm">{totalAppointments}</div>
              </div>
            </Card.Body>
          </Card>
        </Col>
        <Col sm={6} lg={4}>
          <Card className="md-kpi-card h-100">
            <Card.Body className="d-flex align-items-center gap-3 p-4">
              <span className="md-kpi-icon" aria-hidden="true">
                <Receipt size={20} />
              </span>
              <div>
                <div className="text-muted small">Pending Invoices</div>
                <div className="fs-3 fw-bold lh-sm text-warning">{pendingInvoices.length}</div>
              </div>
            </Card.Body>
          </Card>
        </Col>
        <Col lg={4}>
          <Card className="md-kpi-card h-100">
            <Card.Body className="d-flex align-items-center justify-content-between gap-3 p-4">
              <div>
                <div className="text-muted small">Need a consultation?</div>
                <div className="fw-semibold">Pick a specialist &amp; slot</div>
              </div>
              <Link
                to="/doctors"
                className="btn btn-primary btn-sm d-inline-flex align-items-center gap-1"
              >
                <CalendarPlus size={15} aria-hidden="true" />
                <span>Book</span>
              </Link>
            </Card.Body>
          </Card>
        </Col>
      </Row>

      <Row className="g-4">
        <Col lg={5}>
          <Card className="h-100">
            <Card.Header className="fw-semibold py-3 px-4 d-flex align-items-center gap-2">
              <User size={16} className="text-primary" aria-hidden="true" />
              <span>Patient Profile</span>
            </Card.Header>
            <ListGroup variant="flush">
              <ListGroup.Item className="px-4 py-3 d-flex justify-content-between">
                <span className="text-muted">Patient ID</span>
                <span className="fw-semibold">#{user.patientProfile?.patientId ?? '—'}</span>
              </ListGroup.Item>
              <ListGroup.Item className="px-4 py-3 d-flex justify-content-between">
                <span className="text-muted">Date of Birth</span>
                <span>{user.patientProfile?.dateOfBirth ?? '—'}</span>
              </ListGroup.Item>
              <ListGroup.Item className="px-4 py-3 d-flex justify-content-between">
                <span className="text-muted">Gender</span>
                <span>{user.patientProfile?.gender ?? '—'}</span>
              </ListGroup.Item>
              <ListGroup.Item className="px-4 py-3 d-flex justify-content-between">
                <span className="text-muted">Phone</span>
                <span>{user.phone || 'Not provided'}</span>
              </ListGroup.Item>
            </ListGroup>
            <Card.Body className="d-flex gap-2 p-4">
              <Link to="/doctors" className="btn btn-primary btn-sm">
                Book Appointment
              </Link>
              <Link to="/appointments" className="btn btn-outline-secondary btn-sm">
                All Visits
              </Link>
            </Card.Body>
          </Card>
        </Col>

        <Col lg={7}>
          <Card className="h-100">
            <Card.Header className="d-flex justify-content-between align-items-center py-3 px-4">
              <span className="fw-semibold">Recent Appointments</span>
              <Link to="/appointments" className="small text-decoration-none">
                View all
              </Link>
            </Card.Header>
            <Card.Body className="p-0">
              {appointmentsQuery.error && (
                <div className="p-3">
                  <ErrorAlert message={extractApiErrorMessage(appointmentsQuery.error)} />
                </div>
              )}
              {appointmentsQuery.isLoading ? (
                <Loader variant="table" rows={4} label="Loading visits..." />
              ) : (
                <>
                  <div className="md-table-wrap">
                    <Table size="sm" hover className="md-table align-middle">
                      <thead>
                        <tr>
                          <th>Appt #</th>
                          <th>Date &amp; Time</th>
                          <th>Status</th>
                          <th className="text-end">Action</th>
                        </tr>
                      </thead>
                      <tbody>
                        {appointmentsQuery.data?.content.map((appt) => (
                          <tr key={appt.id}>
                            <td className="fw-semibold">{appt.appointmentNo}</td>
                            <td>
                              {appt.slotStart.slice(0, 10)} · {formatSlotTime(appt.slotStart)}
                            </td>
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
                  {appointmentsQuery.data?.content.length === 0 && (
                    <EmptyState
                      title="No appointments yet"
                      message="Book your first clinic visit with an active specialist."
                      action={
                        <Link to="/doctors" className="btn btn-primary btn-sm">
                          Find a Doctor
                        </Link>
                      }
                    />
                  )}
                </>
              )}
            </Card.Body>
          </Card>
        </Col>
      </Row>

      <Card>
        <Card.Header className="d-flex justify-content-between align-items-center py-3 px-4">
          <span className="fw-semibold">Recent Invoices</span>
          <Link to="/invoices" className="small text-decoration-none">
            View all
          </Link>
        </Card.Header>
        <Card.Body className="p-0">
          {invoicesQuery.isLoading ? (
            <Loader variant="table" rows={3} label="Loading invoices..." />
          ) : (
            <>
              <div className="md-table-wrap">
                <Table size="sm" hover className="md-table align-middle">
                  <thead>
                    <tr>
                      <th>Invoice #</th>
                      <th>Appt ID</th>
                      <th>Total</th>
                      <th>Status</th>
                      <th className="text-end">View</th>
                    </tr>
                  </thead>
                  <tbody>
                    {invoicesQuery.data?.content.map((inv) => (
                      <tr key={inv.id}>
                        <td className="fw-semibold">{inv.invoiceNo}</td>
                        <td>#{inv.appointmentId}</td>
                        <td className="fw-medium">{formatCurrency(inv.totalAmount)}</td>
                        <td>
                          <StatusBadge status={inv.status} />
                        </td>
                        <td className="text-end">
                          <Link
                            to={`/invoices/${inv.id}`}
                            className="btn btn-sm btn-outline-primary"
                          >
                            Details
                          </Link>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </Table>
              </div>
              {invoicesQuery.data?.content.length === 0 && (
                <EmptyState
                  icon={<Receipt size={22} />}
                  title="No invoices yet"
                  message="Invoices appear automatically once a visit is completed."
                />
              )}
            </>
          )}
        </Card.Body>
      </Card>
    </div>
  );
}
