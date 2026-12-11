import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Card, Col, Form, Row, Table } from 'react-bootstrap';
import { Link } from 'react-router-dom';
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  Legend,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { reportApi } from '../../api/reportApi';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { UserProfile } from '../../types';
import { formatCurrency } from '../../utils/currency';
import { addDaysIsoDate, todayIsoDate } from '../../utils/dateUtils';

export function AdminDashboard({ user }: { user: UserProfile }) {
  const today = todayIsoDate();
  const [reportDate, setReportDate] = useState(today);
  const [fromDate, setFromDate] = useState(addDaysIsoDate(-6));
  const [toDate, setToDate] = useState(today);

  const isAdmin = user.role === 'ADMIN';

  const dailyQuery = useQuery({
    queryKey: ['daily-report', reportDate],
    queryFn: () => reportApi.getDailyReport(reportDate),
  });

  const revenueQuery = useQuery({
    queryKey: ['revenue-report', fromDate, toDate],
    queryFn: () => reportApi.getRevenueReport(fromDate, toDate),
    enabled: isAdmin,
  });

  const daily = dailyQuery.data;
  const rev = revenueQuery.data;

  return (
    <div className="d-flex flex-column gap-4">
      <Row className="g-3 align-items-end">
        <Col md={4}>
          <Form.Label className="small fw-semibold">Daily Report Date</Form.Label>
          <Form.Control
            type="date"
            value={reportDate}
            onChange={(e) => setReportDate(e.target.value)}
          />
        </Col>
        {isAdmin && (
          <>
            <Col md={4}>
              <Form.Label className="small fw-semibold">Revenue From</Form.Label>
              <Form.Control
                type="date"
                value={fromDate}
                onChange={(e) => setFromDate(e.target.value)}
              />
            </Col>
            <Col md={4}>
              <Form.Label className="small fw-semibold">Revenue To</Form.Label>
              <Form.Control
                type="date"
                value={toDate}
                onChange={(e) => setToDate(e.target.value)}
              />
            </Col>
          </>
        )}
      </Row>

      {dailyQuery.error && <ErrorAlert message={extractApiErrorMessage(dailyQuery.error)} />}
      {revenueQuery.error && <ErrorAlert message={extractApiErrorMessage(revenueQuery.error)} />}

      <Row className="g-3">
        <Col sm={6} lg={3}>
          <Card className="border-0 shadow-sm h-100">
            <Card.Body>
              <div className="text-muted small">Appointments ({reportDate})</div>
              <div className="fs-3 fw-bold">{daily?.totalAppointments ?? 0}</div>
              <div className="small text-muted">
                Completed: {daily?.countsByStatus?.COMPLETED ?? 0}
              </div>
            </Card.Body>
          </Card>
        </Col>
        <Col sm={6} lg={3}>
          <Card className="border-0 shadow-sm h-100">
            <Card.Body>
              <div className="text-muted small">No-Show Rate</div>
              <div className="fs-3 fw-bold text-danger">
                {daily ? `${daily.noShowRate}%` : '0%'}
              </div>
              <div className="small text-muted">No-shows: {daily?.noShowCount ?? 0}</div>
            </Card.Body>
          </Card>
        </Col>
        {isAdmin ? (
          <>
            <Col sm={6} lg={3}>
              <Card className="border-0 shadow-sm h-100">
                <Card.Body>
                  <div className="text-muted small">Collected Revenue</div>
                  <div className="fs-3 fw-bold text-success">
                    {formatCurrency(rev?.collectedRevenue ?? 0)}
                  </div>
                  <div className="small text-muted">Paid invoices: {rev?.paidInvoices ?? 0}</div>
                </Card.Body>
              </Card>
            </Col>
            <Col sm={6} lg={3}>
              <Card className="border-0 shadow-sm h-100">
                <Card.Body>
                  <div className="text-muted small">Pending Receivables</div>
                  <div className="fs-3 fw-bold text-warning">
                    {formatCurrency(rev?.pendingAmount ?? 0)}
                  </div>
                  <div className="small text-muted">
                    Pending invoices: {rev?.pendingInvoices ?? 0}
                  </div>
                </Card.Body>
              </Card>
            </Col>
          </>
        ) : (
          <Col lg={6}>
            <Card className="border-0 shadow-sm h-100">
              <Card.Body className="d-flex flex-column justify-content-center gap-2">
                <div className="fw-semibold">Front Desk Quick Links</div>
                <div className="d-flex flex-wrap gap-2">
                  <Link to="/doctors" className="btn btn-sm btn-primary">
                    Book for Patient
                  </Link>
                  <Link to="/appointments" className="btn btn-sm btn-outline-secondary">
                    Check-In Queue
                  </Link>
                  <Link to="/invoices" className="btn btn-sm btn-outline-success">
                    Collect Payments
                  </Link>
                </div>
              </Card.Body>
            </Card>
          </Col>
        )}
      </Row>

      <Row className="g-4">
        <Col lg={isAdmin ? 6 : 12}>
          <Card className="border-0 shadow-sm h-100">
            <Card.Header className="bg-white fw-semibold">
              Appointments &amp; No-Shows (7 Days Ending {reportDate})
            </Card.Header>
            <Card.Body style={{ height: 300 }}>
              {dailyQuery.isLoading ? (
                <Loader label="Loading chart..." />
              ) : (
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={daily?.last7Days ?? []}>
                    <CartesianGrid strokeDasharray="3 3" />
                    <XAxis dataKey="date" tickFormatter={(v: string) => v.slice(5)} />
                    <YAxis allowDecimals={false} />
                    <Tooltip />
                    <Legend />
                    <Bar dataKey="total" name="Total" fill="#0d6efd" />
                    <Bar dataKey="completed" name="Completed" fill="#198754" />
                    <Bar dataKey="noShow" name="No-Show" fill="#dc3545" />
                  </BarChart>
                </ResponsiveContainer>
              )}
            </Card.Body>
          </Card>
        </Col>

        {isAdmin && (
          <Col lg={6}>
            <Card className="border-0 shadow-sm h-100">
              <Card.Header className="bg-white fw-semibold">
                Revenue Trend ({fromDate} to {toDate})
              </Card.Header>
              <Card.Body style={{ height: 300 }}>
                {revenueQuery.isLoading ? (
                  <Loader label="Loading revenue chart..." />
                ) : (
                  <ResponsiveContainer width="100%" height="100%">
                    <AreaChart data={rev?.dailyRevenue ?? []}>
                      <CartesianGrid strokeDasharray="3 3" />
                      <XAxis dataKey="date" tickFormatter={(v: string) => v.slice(5)} />
                      <YAxis />
                      <Tooltip />
                      <Area
                        type="monotone"
                        dataKey="revenue"
                        name="Revenue (INR)"
                        stroke="#198754"
                        fill="#d1e7dd"
                      />
                    </AreaChart>
                  </ResponsiveContainer>
                )}
              </Card.Body>
            </Card>
          </Col>
        )}
      </Row>

      <Row className="g-4">
        <Col lg={isAdmin ? 6 : 12}>
          <Card className="border-0 shadow-sm">
            <Card.Header className="bg-white fw-semibold">
              Status Breakdown ({reportDate})
            </Card.Header>
            <Card.Body className="p-0">
              <Table size="sm" className="mb-0">
                <tbody>
                  {daily &&
                    Object.entries(daily.countsByStatus).map(([status, count]) => (
                      <tr key={status}>
                        <td className="ps-3">{status.replace('_', ' ')}</td>
                        <td className="pe-3 text-end fw-semibold">{count}</td>
                      </tr>
                    ))}
                </tbody>
              </Table>
            </Card.Body>
          </Card>
        </Col>

        {isAdmin && rev && (
          <Col lg={6}>
            <Card className="border-0 shadow-sm">
              <Card.Header className="bg-white fw-semibold">
                Revenue by Payment Method
              </Card.Header>
              <Card.Body className="p-0">
                <Table size="sm" className="mb-0">
                  <tbody>
                    {Object.entries(rev.revenueByMethod).map(([method, amount]) => (
                      <tr key={method}>
                        <td className="ps-3">{method}</td>
                        <td className="pe-3 text-end fw-semibold">{formatCurrency(amount)}</td>
                      </tr>
                    ))}
                    <tr>
                      <td className="ps-3 text-muted">Discounts Given</td>
                      <td className="pe-3 text-end text-muted">
                        {formatCurrency(rev.totalDiscounts)}
                      </td>
                    </tr>
                  </tbody>
                </Table>
              </Card.Body>
            </Card>
          </Col>
        )}
      </Row>
    </div>
  );
}
