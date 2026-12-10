import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Badge, Button, Card, Col, Container, Form, Row, Table } from 'react-bootstrap';
import { Link } from 'react-router-dom';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { billingApi } from '../../api/billingApi';
import { useAuth } from '../../auth/useAuth';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { Pagination } from '../../components/Pagination';
import { InvoiceStatus } from '../../types';
import { formatCurrency } from '../../utils/currency';

const INVOICE_STATUS_VARIANTS: Record<InvoiceStatus, string> = {
  PENDING: 'warning',
  PAID: 'success',
  CANCELLED: 'secondary',
  REFUNDED: 'info',
};

export function InvoiceList() {
  const { user } = useAuth();
  const [status, setStatus] = useState<InvoiceStatus | ''>('');
  const [page, setPage] = useState(0);

  const { data, isLoading, error } = useQuery({
    queryKey: ['invoices', status, page],
    queryFn: () => billingApi.listInvoices({ status, page, size: 10 }),
  });

  return (
    <Container className="py-4">
      <Row className="align-items-center mb-4 g-3">
        <Col md={7}>
          <h2 className="fw-bold mb-1">Invoices</h2>
          <p className="text-muted mb-0">
            {user?.role === 'PATIENT'
              ? 'Your visit bills and payment receipts'
              : user?.role === 'DOCTOR'
                ? 'Invoices generated for your completed consultations'
                : 'Clinic billing, discounts, and payment collection'}
          </p>
        </Col>
        <Col md={3}>
          <Form.Select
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
        <Col md={2}>
          {status && (
            <Button
              variant="outline-secondary"
              className="w-100"
              onClick={() => {
                setStatus('');
                setPage(0);
              }}
            >
              Reset
            </Button>
          )}
        </Col>
      </Row>

      {error && <ErrorAlert message={extractApiErrorMessage(error, 'Failed to load invoices')} />}

      {isLoading ? (
        <Loader label="Loading invoices..." />
      ) : (
        <Card className="border-0 shadow-sm">
          <Card.Body className="p-0">
            <Table responsive hover className="mb-0 align-middle">
              <thead className="table-light">
                <tr>
                  <th>Invoice #</th>
                  <th>Appt ID</th>
                  <th>Fee</th>
                  <th>Discount</th>
                  <th>Tax</th>
                  <th>Total</th>
                  <th>Status</th>
                  <th className="text-end">Details</th>
                </tr>
              </thead>
              <tbody>
                {data?.content.map((inv) => (
                  <tr key={inv.id}>
                    <td className="fw-semibold">{inv.invoiceNo}</td>
                    <td>#{inv.appointmentId}</td>
                    <td>{formatCurrency(inv.consultationFee)}</td>
                    <td>{formatCurrency(inv.discountAmount)}</td>
                    <td>{formatCurrency(inv.taxAmount)}</td>
                    <td className="fw-bold">{formatCurrency(inv.totalAmount)}</td>
                    <td>
                      <Badge bg={INVOICE_STATUS_VARIANTS[inv.status]}>{inv.status}</Badge>
                    </td>
                    <td className="text-end">
                      <Link to={`/invoices/${inv.id}`} className="btn btn-sm btn-outline-primary">
                        View
                      </Link>
                    </td>
                  </tr>
                ))}
                {data?.content.length === 0 && (
                  <tr>
                    <td colSpan={8} className="text-center py-4 text-muted">
                      No invoices found. Invoices are created automatically when appointments are
                      marked COMPLETED.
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
