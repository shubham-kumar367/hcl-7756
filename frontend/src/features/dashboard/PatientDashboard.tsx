import { useQuery } from '@tanstack/react-query';
import { Alert, Badge, Card, Col, ListGroup, Row, Table } from 'react-bootstrap';
import { Link } from 'react-router-dom';
import { billingApi } from '../../api/billingApi';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { StatusBadge } from '../../components/StatusBadge';
import { useAppointments } from '../../hooks/useAppointments';
import { UserProfile } from '../../types';
import { formatCurrency } from '../../utils/currency';
import { formatSlotTime } from '../../utils/dateUtils';
import { extractApiErrorMessage } from '../../api/axiosClient';

export function PatientDashboard({ user }: { user: UserProfile }) {
  const appointmentsQuery = useAppointments({ page: 0, size: 5 });
  const invoicesQuery = useQuery({
    queryKey: ['patient-dashboard-invoices'],
    queryFn: () => billingApi.listInvoices({ page: 0, size: 5 }),
  });

  const pendingInvoices =
    invoicesQuery.data?.content.filter((inv) => inv.status === 'PENDING') ?? [];

  return (
    <div className="d-flex flex-column gap-4">
      {pendingInvoices.length > 0 && (
        <Alert variant="warning" className="mb-0 d-flex justify-content-between align-items-center flex-wrap gap-2">
          <div>
            You have <strong>{pendingInvoices.length}</strong> pending invoice(s) awaiting payment at
            the clinic desk.
          </div>
          <Link to="/invoices" className="btn btn-sm btn-outline-dark">
            View Invoices
          </Link>
        </Alert>
      )}

      <Row className="g-4">
        <Col lg={5}>
          <Card className="border-0 shadow-sm h-100">
            <Card.Header className="bg-white fw-semibold">Patient Profile</Card.Header>
            <ListGroup variant="flush">
              <ListGroup.Item>
                <strong>Patient ID:</strong> #{user.patientProfile?.patientId ?? '—'}
              </ListGroup.Item>
              <ListGroup.Item>
                <strong>Date of Birth:</strong> {user.patientProfile?.dateOfBirth ?? '—'}
              </ListGroup.Item>
              <ListGroup.Item>
                <strong>Gender:</strong> {user.patientProfile?.gender ?? '—'}
              </ListGroup.Item>
              <ListGroup.Item>
                <strong>Phone:</strong> {user.phone || 'Not provided'}
              </ListGroup.Item>
            </ListGroup>
            <Card.Body className="d-flex gap-2">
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
          <Card className="border-0 shadow-sm h-100">
            <Card.Header className="bg-white d-flex justify-content-between align-items-center">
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
                <Loader label="Loading visits..." />
              ) : (
                <Table size="sm" hover responsive className="mb-0 align-middle">
                  <thead className="table-light">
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
                    {appointmentsQuery.data?.content.length === 0 && (
                      <tr>
                        <td colSpan={4} className="text-center py-4 text-muted">
                          No appointments yet.
                        </td>
                      </tr>
                    )}
                  </tbody>
                </Table>
              )}
            </Card.Body>
          </Card>
        </Col>
      </Row>

      <Card className="border-0 shadow-sm">
        <Card.Header className="bg-white d-flex justify-content-between align-items-center">
          <span className="fw-semibold">Recent Invoices</span>
          <Link to="/invoices" className="small text-decoration-none">
            View all
          </Link>
        </Card.Header>
        <Card.Body className="p-0">
          {invoicesQuery.isLoading ? (
            <Loader label="Loading invoices..." />
          ) : (
            <Table size="sm" hover responsive className="mb-0 align-middle">
              <thead className="table-light">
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
                    <td>{formatCurrency(inv.totalAmount)}</td>
                    <td>
                      <Badge bg={inv.status === 'PAID' ? 'success' : 'warning'}>{inv.status}</Badge>
                    </td>
                    <td className="text-end">
                      <Link to={`/invoices/${inv.id}`} className="btn btn-sm btn-outline-primary">
                        Details
                      </Link>
                    </td>
                  </tr>
                ))}
                {invoicesQuery.data?.content.length === 0 && (
                  <tr>
                    <td colSpan={5} className="text-center py-4 text-muted">
                      No invoices yet.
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
