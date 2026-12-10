import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Badge, Button, Card, Col, Container, Form, ListGroup, Row, Table } from 'react-bootstrap';
import { Link, useParams } from 'react-router-dom';
import { z } from 'zod';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { billingApi } from '../../api/billingApi';
import { useAuth } from '../../auth/useAuth';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { formatCurrency } from '../../utils/currency';
import { PaymentForm } from './PaymentForm';

const discountSchema = z.object({
  discountAmount: z.coerce.number().min(0, 'Discount cannot be negative'),
});

type DiscountFormValues = z.infer<typeof discountSchema>;

export function InvoiceView() {
  const { id } = useParams<{ id: string }>();
  const invoiceId = Number(id);
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const [discountError, setDiscountError] = useState<string | null>(null);

  const invoiceQuery = useQuery({
    queryKey: ['invoice', invoiceId],
    queryFn: () => billingApi.getInvoice(invoiceId),
    enabled: Number.isFinite(invoiceId) && invoiceId > 0,
  });

  const discountForm = useForm<DiscountFormValues>({
    resolver: zodResolver(discountSchema),
    defaultValues: { discountAmount: 0 },
  });

  useEffect(() => {
    if (invoiceQuery.data) {
      discountForm.reset({ discountAmount: invoiceQuery.data.discountAmount });
    }
  }, [invoiceQuery.data, discountForm]);

  const discountMutation = useMutation({
    mutationFn: (values: DiscountFormValues) => billingApi.applyDiscount(invoiceId, values),
    onSuccess: () => {
      setDiscountError(null);
      queryClient.invalidateQueries({ queryKey: ['invoice', invoiceId] });
      queryClient.invalidateQueries({ queryKey: ['invoices'] });
    },
    onError: (err) => setDiscountError(extractApiErrorMessage(err, 'Failed to apply discount')),
  });

  if (invoiceQuery.isLoading) {
    return <Loader label="Loading invoice..." />;
  }

  if (invoiceQuery.error || !invoiceQuery.data) {
    return (
      <Container className="py-4">
        <ErrorAlert message={extractApiErrorMessage(invoiceQuery.error, 'Invoice not found')} />
        <Link to="/invoices" className="btn btn-outline-secondary">
          Back to Invoices
        </Link>
      </Container>
    );
  }

  const inv = invoiceQuery.data;
  const isStaff = user?.role === 'RECEPTIONIST' || user?.role === 'ADMIN';
  const receptionistLimit = Number((inv.consultationFee * 0.2).toFixed(2));

  return (
    <Container className="py-4">
      <div className="mb-3">
        <Link to="/invoices" className="text-decoration-none small">
          &larr; Back to Invoices
        </Link>
      </div>

      <Row className="g-4">
        <Col lg={6}>
          <Card className="border-0 shadow-sm mb-4">
            <Card.Header className="bg-white d-flex justify-content-between align-items-center">
              <span className="fw-bold">Invoice {inv.invoiceNo}</span>
              <Badge bg={inv.status === 'PAID' ? 'success' : 'warning'}>{inv.status}</Badge>
            </Card.Header>
            <ListGroup variant="flush">
              <ListGroup.Item>
                <strong>Appointment ID:</strong>{' '}
                <Link to={`/appointments/${inv.appointmentId}`}>#{inv.appointmentId}</Link>
              </ListGroup.Item>
              <ListGroup.Item>
                <strong>Patient ID:</strong> #{inv.patientId} · <strong>Doctor ID:</strong> #
                {inv.doctorId}
              </ListGroup.Item>
              <ListGroup.Item>
                <strong>Consultation Fee:</strong> {formatCurrency(inv.consultationFee)}
              </ListGroup.Item>
              <ListGroup.Item>
                <strong>Discount:</strong> -{formatCurrency(inv.discountAmount)}
                {inv.discountApprovedBy && (
                  <span className="small text-muted ms-2">
                    (Approved by Admin #{inv.discountApprovedBy})
                  </span>
                )}
              </ListGroup.Item>
              <ListGroup.Item>
                <strong>Tax:</strong> +{formatCurrency(inv.taxAmount)}
              </ListGroup.Item>
              <ListGroup.Item className="fs-5 fw-bold">
                Total Amount: {formatCurrency(inv.totalAmount)}
              </ListGroup.Item>
            </ListGroup>
          </Card>

          <Card className="border-0 shadow-sm">
            <Card.Header className="bg-white fw-semibold">Payments</Card.Header>
            <Card.Body className="p-0">
              <Table size="sm" responsive className="mb-0 align-middle">
                <thead className="table-light">
                  <tr>
                    <th>Method</th>
                    <th>Amount</th>
                    <th>Ref</th>
                    <th>Paid At</th>
                  </tr>
                </thead>
                <tbody>
                  {inv.payments.map((p) => (
                    <tr key={p.id}>
                      <td>{p.method}</td>
                      <td className="fw-semibold">{formatCurrency(p.amount)}</td>
                      <td>{p.transactionRef || '—'}</td>
                      <td className="small text-muted">
                        {p.paidAt.replace('T', ' ').slice(0, 19)}
                      </td>
                    </tr>
                  ))}
                  {inv.payments.length === 0 && (
                    <tr>
                      <td colSpan={4} className="text-center py-3 text-muted">
                        No payments recorded yet.
                      </td>
                    </tr>
                  )}
                </tbody>
              </Table>
            </Card.Body>
          </Card>
        </Col>

        {isStaff && inv.status === 'PENDING' && (
          <Col lg={6} className="d-flex flex-column gap-4">
            <Card className="border-0 shadow-sm">
              <Card.Header className="bg-white fw-semibold">Apply Discount</Card.Header>
              <Card.Body>
                <ErrorAlert message={discountError} />
                {user?.role === 'RECEPTIONIST' && (
                  <p className="small text-muted mb-2">
                    Receptionist limit: up to 20% ({formatCurrency(receptionistLimit)}). Higher
                    discounts require Admin approval.
                  </p>
                )}
                <Form
                  onSubmit={discountForm.handleSubmit((v) => discountMutation.mutate(v))}
                  className="d-flex gap-2 align-items-start"
                >
                  <Form.Control
                    type="number"
                    step="0.01"
                    isInvalid={Boolean(discountForm.formState.errors.discountAmount)}
                    {...discountForm.register('discountAmount')}
                  />
                  <Button
                    type="submit"
                    variant="outline-primary"
                    disabled={discountMutation.isPending}
                  >
                    {discountMutation.isPending ? 'Updating...' : 'Apply'}
                  </Button>
                </Form>
              </Card.Body>
            </Card>

            <PaymentForm invoice={inv} />
          </Col>
        )}
      </Row>
    </Container>
  );
}
