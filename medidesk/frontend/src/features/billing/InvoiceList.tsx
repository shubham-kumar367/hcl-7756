import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Download, Receipt, RotateCcw } from 'lucide-react';
import { Button, Card, Col, Container, Form, Row, Spinner, Table } from 'react-bootstrap';
import { Link } from 'react-router-dom';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { billingApi } from '../../api/billingApi';
import { useAuth } from '../../auth/useAuth';
import { EmptyState } from '../../components/EmptyState';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { Pagination } from '../../components/Pagination';
import { StatusBadge } from '../../components/StatusBadge';
import { InvoiceStatus } from '../../types';
import { formatCurrency } from '../../utils/currency';
import { extractDownloadErrorMessage, triggerBrowserDownload } from '../../utils/fileDownload';

export function InvoiceList() {
  const { user } = useAuth();
  const [status, setStatus] = useState<InvoiceStatus | ''>('');
  const [page, setPage] = useState(0);
  const [downloadingId, setDownloadingId] = useState<number | null>(null);
  const [downloadError, setDownloadError] = useState<string | null>(null);

  const { data, isLoading, error, refetch } = useQuery({
    queryKey: ['invoices', status, page],
    queryFn: () => billingApi.listInvoices({ status, page, size: 10 }),
  });

  const handleDownloadPdf = async (invoiceId: number, invoiceNo: string) => {
    setDownloadError(null);
    setDownloadingId(invoiceId);
    try {
      const { blob, filename } = await billingApi.downloadPdf(invoiceId, invoiceNo);
      triggerBrowserDownload(blob, filename);
    } catch (err) {
      setDownloadError(await extractDownloadErrorMessage(err));
    } finally {
      setDownloadingId(null);
    }
  };

  return (
    <Container fluid="xl" className="py-4 px-3 px-lg-4">
      <div className="md-page-header">
        <div>
          <h1 className="h3 fw-bold mb-1">Invoices</h1>
          <p className="text-muted small mb-0">
            {user?.role === 'PATIENT'
              ? 'Your visit bills and payment receipts'
              : user?.role === 'DOCTOR'
                ? 'Invoices generated for your completed consultations'
                : 'Clinic billing, discounts, and payment collection'}
          </p>
        </div>
      </div>

      <Card className="mb-4">
        <Card.Body className="p-3">
          <Row className="g-3 align-items-end">
            <Col sm={6} md={4}>
              <Form.Label htmlFor="invoiceStatusFilter" className="small fw-semibold mb-1">
                Invoice Status
              </Form.Label>
              <Form.Select
                id="invoiceStatusFilter"
                value={status}
                onChange={(e) => {
                  setStatus(e.target.value as InvoiceStatus | '');
                  setPage(0);
                }}
              >
                <option value="">All Statuses</option>
                <option value="PENDING">PENDING</option>
                <option value="PAID">PAID</option>
                <option value="CANCELLED">CANCELLED</option>
                <option value="REFUNDED">REFUNDED</option>
              </Form.Select>
            </Col>
            <Col md={8} className="d-flex justify-content-md-end">
              {status && (
                <Button
                  variant="outline-secondary"
                  size="sm"
                  onClick={() => {
                    setStatus('');
                    setPage(0);
                  }}
                  className="d-inline-flex align-items-center gap-1"
                >
                  <RotateCcw size={14} aria-hidden="true" />
                  <span>Reset Filter</span>
                </Button>
              )}
            </Col>
          </Row>
        </Card.Body>
      </Card>

      <ErrorAlert message={downloadError} />

      {error && (
        <ErrorAlert
          message={extractApiErrorMessage(error, 'Failed to load invoices')}
          onRetry={() => refetch()}
        />
      )}

      {isLoading ? (
        <Card>
          <Loader variant="table" rows={5} label="Loading invoices..." />
        </Card>
      ) : (
        <Card>
          <Card.Body className="p-0">
            <div className="md-table-wrap">
              <Table hover className="md-table align-middle">
                <thead>
                  <tr>
                    <th>Invoice #</th>
                    <th>Appt ID</th>
                    <th>Fee</th>
                    <th>Discount</th>
                    <th>Tax</th>
                    <th>Total</th>
                    <th>Status</th>
                    <th className="text-end">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {data?.content.map((inv) => {
                    const isDownloading = downloadingId === inv.id;
                    return (
                      <tr key={inv.id}>
                        <td className="fw-semibold">{inv.invoiceNo}</td>
                        <td>#{inv.appointmentId}</td>
                        <td>{formatCurrency(inv.consultationFee)}</td>
                        <td>{formatCurrency(inv.discountAmount)}</td>
                        <td>{formatCurrency(inv.taxAmount)}</td>
                        <td className="fw-bold">{formatCurrency(inv.totalAmount)}</td>
                        <td>
                          <StatusBadge status={inv.status} />
                        </td>
                        <td className="text-end">
                          <div className="d-inline-flex flex-wrap gap-2 justify-content-end">
                            <Button
                              type="button"
                              variant="outline-secondary"
                              size="sm"
                              disabled={isDownloading}
                              onClick={() => handleDownloadPdf(inv.id, inv.invoiceNo)}
                              className="d-inline-flex align-items-center gap-1"
                              aria-label={`Download PDF for ${inv.invoiceNo}`}
                            >
                              {isDownloading ? (
                                <Spinner animation="border" size="sm" aria-hidden="true" />
                              ) : (
                                <Download size={14} aria-hidden="true" />
                              )}
                              <span>{isDownloading ? 'Downloading...' : 'Download PDF'}</span>
                            </Button>
                            <Link to={`/invoices/${inv.id}`} className="btn btn-sm btn-outline-primary">
                              View
                            </Link>
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </Table>
            </div>
            {data?.content.length === 0 && (
              <EmptyState
                icon={<Receipt size={24} />}
                title="No invoices found"
                message="Invoices are generated automatically when appointments are marked COMPLETED."
                action={
                  status ? (
                    <Button
                      variant="outline-primary"
                      size="sm"
                      onClick={() => {
                        setStatus('');
                        setPage(0);
                      }}
                    >
                      Show All Invoices
                    </Button>
                  ) : undefined
                }
              />
            )}
          </Card.Body>
        </Card>
      )}

      {data && <Pagination page={data.number} totalPages={data.totalPages} onPageChange={setPage} />}
    </Container>
  );
}
