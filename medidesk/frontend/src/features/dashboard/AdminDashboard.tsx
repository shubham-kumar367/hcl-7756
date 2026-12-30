import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { CalendarCheck, Clock, Download, IndianRupee, Star, UserX } from 'lucide-react';
import { Button, Card, Col, Form, Row, Spinner, Table } from 'react-bootstrap';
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
import { feedbackApi } from '../../api/feedbackApi';
import { reportApi } from '../../api/reportApi';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { StatusBadge } from '../../components/StatusBadge';
import { useToast } from '../../components/ToastContext';
import { useChartTheme } from '../../theme/useChartTheme';
import { AppointmentStatus, UserProfile } from '../../types';
import { formatCurrency } from '../../utils/currency';
import { addDaysIsoDate, todayIsoDate } from '../../utils/dateUtils';
import { extractDownloadErrorMessage, triggerBrowserDownload } from '../../utils/fileDownload';

export function AdminDashboard({ user }: { user: UserProfile }) {
  const today = todayIsoDate();
  const [reportDate, setReportDate] = useState(today);
  const [fromDate, setFromDate] = useState(addDaysIsoDate(-6));
  const [toDate, setToDate] = useState(today);
  const [exportingCsv, setExportingCsv] = useState<'daily' | 'revenue' | null>(null);
  const [exportError, setExportError] = useState<string | null>(null);
  const { showToast } = useToast();
  const chartTheme = useChartTheme();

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

  const feedbackSummaryQuery = useQuery({
    queryKey: ['admin-feedback-summary'],
    queryFn: () => feedbackApi.getAdminSummary(),
    enabled: isAdmin,
  });

  const daily = dailyQuery.data;
  const rev = revenueQuery.data;
  const fbSummary = feedbackSummaryQuery.data;

  const handleExportCsv = async (type: 'daily' | 'revenue') => {
    setExportError(null);
    setExportingCsv(type);
    try {
      const result =
        type === 'daily'
          ? await reportApi.exportDailyCsv(reportDate)
          : await reportApi.exportRevenueCsv(fromDate, toDate);
      triggerBrowserDownload(result.blob, result.filename);
      showToast(
        type === 'daily' ? 'Daily report CSV downloaded.' : 'Revenue report CSV downloaded.',
        'success'
      );
    } catch (err) {
      setExportError(await extractDownloadErrorMessage(err, 'Failed to export report CSV'));
    } finally {
      setExportingCsv(null);
    }
  };

  return (
    <div className="d-flex flex-column gap-4">
      <Card>
        <Card.Body className="p-3 p-sm-4">
          <Row className="g-3 align-items-end">
            <Col md={4}>
              <Form.Group controlId="adminDailyDate">
                <Form.Label className="small fw-semibold">Daily Report Date</Form.Label>
                <Form.Control
                  type="date"
                  value={reportDate}
                  onChange={(e) => setReportDate(e.target.value)}
                />
              </Form.Group>
            </Col>
            {isAdmin && (
              <>
                <Col md={4}>
                  <Form.Group controlId="adminRevFrom">
                    <Form.Label className="small fw-semibold">Revenue From</Form.Label>
                    <Form.Control
                      type="date"
                      value={fromDate}
                      onChange={(e) => setFromDate(e.target.value)}
                    />
                  </Form.Group>
                </Col>
                <Col md={4}>
                  <Form.Group controlId="adminRevTo">
                    <Form.Label className="small fw-semibold">Revenue To</Form.Label>
                    <Form.Control
                      type="date"
                      value={toDate}
                      onChange={(e) => setToDate(e.target.value)}
                    />
                  </Form.Group>
                </Col>
              </>
            )}
          </Row>
          <div className="mt-3 pt-3 border-top d-flex flex-wrap gap-2">
            <Button
              type="button"
              variant="outline-primary"
              size="sm"
              disabled={exportingCsv !== null}
              onClick={() => handleExportCsv('daily')}
              className="d-inline-flex align-items-center gap-1"
            >
              {exportingCsv === 'daily' ? (
                <Spinner animation="border" size="sm" aria-hidden="true" />
              ) : (
                <Download size={14} aria-hidden="true" />
              )}
              <span>{exportingCsv === 'daily' ? 'Exporting...' : 'Export Daily CSV'}</span>
            </Button>
            {isAdmin && (
              <Button
                type="button"
                variant="outline-secondary"
                size="sm"
                disabled={exportingCsv !== null}
                onClick={() => handleExportCsv('revenue')}
                className="d-inline-flex align-items-center gap-1"
              >
                {exportingCsv === 'revenue' ? (
                  <Spinner animation="border" size="sm" aria-hidden="true" />
                ) : (
                  <Download size={14} aria-hidden="true" />
                )}
                <span>{exportingCsv === 'revenue' ? 'Exporting...' : 'Export Revenue CSV'}</span>
              </Button>
            )}
          </div>
        </Card.Body>
      </Card>

      <ErrorAlert message={exportError} />

      {dailyQuery.error && (
        <ErrorAlert
          message={extractApiErrorMessage(dailyQuery.error)}
          onRetry={() => dailyQuery.refetch()}
        />
      )}
      {revenueQuery.error && (
        <ErrorAlert
          message={extractApiErrorMessage(revenueQuery.error)}
          onRetry={() => revenueQuery.refetch()}
        />
      )}

      <Row className="g-3">
        <Col sm={6} lg={3}>
          <Card className="md-kpi-card h-100">
            <Card.Body className="p-4 d-flex align-items-start gap-3">
              <span className="md-kpi-icon" aria-hidden="true">
                <CalendarCheck size={20} />
              </span>
              <div>
                <div className="text-muted small">Appointments ({reportDate})</div>
                <div className="fs-3 fw-bold mt-1 lh-sm">{daily?.totalAppointments ?? 0}</div>
                <div className="small text-muted mt-1">
                  Completed: {daily?.countsByStatus?.COMPLETED ?? 0}
                </div>
              </div>
            </Card.Body>
          </Card>
        </Col>
        <Col sm={6} lg={3}>
          <Card className="md-kpi-card h-100">
            <Card.Body className="p-4 d-flex align-items-start gap-3">
              <span className="md-kpi-icon text-danger" aria-hidden="true">
                <UserX size={20} />
              </span>
              <div>
                <div className="text-muted small">No-Show Rate</div>
                <div className="fs-3 fw-bold text-danger mt-1 lh-sm">
                  {daily ? `${daily.noShowRate}%` : '0%'}
                </div>
                <div className="small text-muted mt-1">No-shows: {daily?.noShowCount ?? 0}</div>
              </div>
            </Card.Body>
          </Card>
        </Col>
        {isAdmin ? (
          <>
            <Col sm={6} lg={3}>
              <Card className="md-kpi-card h-100">
                <Card.Body className="p-4 d-flex align-items-start gap-3">
                  <span className="md-kpi-icon text-success" aria-hidden="true">
                    <IndianRupee size={20} />
                  </span>
                  <div>
                    <div className="text-muted small">Collected Revenue</div>
                    <div className="fs-3 fw-bold text-success mt-1 lh-sm">
                      {formatCurrency(rev?.collectedRevenue ?? 0)}
                    </div>
                    <div className="small text-muted mt-1">
                      Paid invoices: {rev?.paidInvoices ?? 0}
                    </div>
                  </div>
                </Card.Body>
              </Card>
            </Col>
            <Col sm={6} lg={3}>
              <Card className="md-kpi-card h-100">
                <Card.Body className="p-4 d-flex align-items-start gap-3">
                  <span className="md-kpi-icon text-warning" aria-hidden="true">
                    <Clock size={20} />
                  </span>
                  <div>
                    <div className="text-muted small">Pending Receivables</div>
                    <div className="fs-3 fw-bold text-warning mt-1 lh-sm">
                      {formatCurrency(rev?.pendingAmount ?? 0)}
                    </div>
                    <div className="small text-muted mt-1">
                      Pending invoices: {rev?.pendingInvoices ?? 0}
                    </div>
                  </div>
                </Card.Body>
              </Card>
            </Col>
            <Col sm={6} lg={3}>
              <Card className="md-kpi-card h-100">
                <Card.Body className="p-4 d-flex align-items-start gap-3">
                  <span className="md-kpi-icon" aria-hidden="true">
                    <Star size={20} />
                  </span>
                  <div>
                    <div className="text-muted small">Average Clinic Rating</div>
                    <div className="fs-3 fw-bold mt-1 lh-sm">
                      {fbSummary && fbSummary.totalCount > 0 && fbSummary.averageRating !== null
                        ? `${fbSummary.averageRating.toFixed(1)} / 5`
                        : 'No ratings yet'}
                    </div>
                    <div className="small text-muted mt-1">
                      <Link to="/admin/feedback" className="text-decoration-none">
                        {fbSummary?.totalCount ?? 0} total reviews → Moderate
                      </Link>
                    </div>
                  </div>
                </Card.Body>
              </Card>
            </Col>
          </>
        ) : (
          <Col lg={6}>
            <Card className="md-kpi-card h-100">
              <Card.Body className="d-flex flex-column justify-content-center gap-2 p-4">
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
          <Card className="h-100">
            <Card.Header className="fw-semibold py-3 px-4">
              Appointments &amp; No-Shows (7 Days Ending {reportDate})
            </Card.Header>
            <Card.Body className="md-chart-box p-3">
              {dailyQuery.isLoading ? (
                <Loader label="Loading chart..." />
              ) : (
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={daily?.last7Days ?? []}>
                    <CartesianGrid strokeDasharray="3 3" stroke={chartTheme.gridStroke} />
                    <XAxis
                      dataKey="date"
                      tickFormatter={(v: string) => v.slice(5)}
                      tick={chartTheme.tickStyle}
                      stroke={chartTheme.axisStroke}
                    />
                    <YAxis
                      allowDecimals={false}
                      tick={chartTheme.tickStyle}
                      stroke={chartTheme.axisStroke}
                    />
                    <Tooltip
                      contentStyle={chartTheme.tooltipContentStyle}
                      labelStyle={chartTheme.tooltipLabelStyle}
                      itemStyle={chartTheme.tooltipItemStyle}
                    />
                    <Legend wrapperStyle={chartTheme.legendStyle} />
                    <Bar dataKey="total" name="Total" fill={chartTheme.series.info} radius={[4, 4, 0, 0]} />
                    <Bar
                      dataKey="completed"
                      name="Completed"
                      fill={chartTheme.series.success}
                      radius={[4, 4, 0, 0]}
                    />
                    <Bar
                      dataKey="noShow"
                      name="No-Show"
                      fill={chartTheme.series.danger}
                      radius={[4, 4, 0, 0]}
                    />
                  </BarChart>
                </ResponsiveContainer>
              )}
            </Card.Body>
          </Card>
        </Col>

        {isAdmin && (
          <Col lg={6}>
            <Card className="h-100">
              <Card.Header className="fw-semibold py-3 px-4">
                Revenue Trend ({fromDate} to {toDate})
              </Card.Header>
              <Card.Body className="md-chart-box p-3">
                {revenueQuery.isLoading ? (
                  <Loader label="Loading revenue chart..." />
                ) : (
                  <ResponsiveContainer width="100%" height="100%">
                    <AreaChart data={rev?.dailyRevenue ?? []}>
                      <CartesianGrid strokeDasharray="3 3" stroke={chartTheme.gridStroke} />
                      <XAxis
                        dataKey="date"
                        tickFormatter={(v: string) => v.slice(5)}
                        tick={chartTheme.tickStyle}
                        stroke={chartTheme.axisStroke}
                      />
                      <YAxis tick={chartTheme.tickStyle} stroke={chartTheme.axisStroke} />
                      <Tooltip
                        contentStyle={chartTheme.tooltipContentStyle}
                        labelStyle={chartTheme.tooltipLabelStyle}
                        itemStyle={chartTheme.tooltipItemStyle}
                      />
                      <Legend wrapperStyle={chartTheme.legendStyle} />
                      <Area
                        type="monotone"
                        dataKey="revenue"
                        name="Revenue (INR)"
                        stroke={chartTheme.series.primary}
                        strokeWidth={2}
                        fill={chartTheme.series.areaFill}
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
          <Card>
            <Card.Header className="fw-semibold py-3 px-4">
              Status Breakdown ({reportDate})
            </Card.Header>
            <Card.Body className="p-0">
              <div className="md-table-wrap">
                <Table size="sm" hover className="md-table mb-0 align-middle">
                  <thead>
                    <tr>
                      <th className="ps-3">Status</th>
                      <th className="pe-3 text-end">Count</th>
                    </tr>
                  </thead>
                  <tbody>
                    {daily &&
                      Object.entries(daily.countsByStatus).map(([status, count]) => (
                        <tr key={status}>
                          <td className="ps-3">
                            <StatusBadge status={status as AppointmentStatus} />
                          </td>
                          <td className="pe-3 text-end fw-semibold">{count}</td>
                        </tr>
                      ))}
                  </tbody>
                </Table>
              </div>
            </Card.Body>
          </Card>
        </Col>

        {isAdmin && rev && (
          <Col lg={6}>
            <Card>
              <Card.Header className="fw-semibold py-3 px-4">
                Revenue by Payment Method
              </Card.Header>
              <Card.Body className="p-0">
                <div className="md-table-wrap">
                  <Table size="sm" hover className="md-table mb-0 align-middle">
                    <thead>
                      <tr>
                        <th className="ps-3">Method</th>
                        <th className="pe-3 text-end">Collected</th>
                      </tr>
                    </thead>
                    <tbody>
                      {Object.entries(rev.revenueByMethod).map(([method, amount]) => (
                        <tr key={method}>
                          <td className="ps-3 fw-medium">{method}</td>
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
                </div>
              </Card.Body>
            </Card>
          </Col>
        )}
      </Row>
    </div>
  );
}
