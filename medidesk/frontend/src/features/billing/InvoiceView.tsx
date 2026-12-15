import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { ArrowLeft, Download, Mail, Percent, Receipt } from 'lucide-react';
import { Button, Card, Col, Container, Form, ListGroup, Row, Spinner, Table } from 'react-bootstrap';
import { Link, useParams } from 'react-router-dom';
import { z } from 'zod';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { billingApi } from '../../api/billingApi';
import { useAuth } from '../../auth/useAuth';
import { EmptyState } from '../../components/EmptyState';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { StatusBadge } from '../../components/StatusBadge';
import { useToast } from '../../components/ToastContext';
import { formatCurrency } from '../../utils/currency';
import { extractDownloadErrorMessage, triggerBrowserDownload } from '../../utils/fileDownload';
import { PaymentForm } from './PaymentForm';

const discountSchema = z.object({
  discountAmount: z.coerce.number().min(0, 'Discount cannot be negative'),
});

type DiscountFormValues = z.infer<typeof discountSchema>;

export function InvoiceView() {
  const { id } = useParams<{ id: string }>();
  const invoiceId = Number(id);
  const { user } = useAuth();
  const { showToast } = useToast();
  const queryClient = useQueryClient();
  const [discountError, setDiscountError] = useState<string | null>(null);
  const [isDownloadingPdf, setIsDownloadingPdf] = useState(false);
  const [pdfError, setPdfError] = useState<string | null>(null);
  const [emailError, setEmailError] = useState<string | null>(null);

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
      showToast('Invoice discount updated.', 'success');
      queryClient.invalidateQueries({ queryKey: ['invoice', invoiceId] });
      queryClient.invalidateQueries({ queryKey: ['invoices'] });
    },
    onError: (err) => setDiscountError(extractApiErrorMessage(err, 'Failed to apply discount')),
  });

  const resendEmailMutation = useMutation({
    mutationFn: () => billingApi.resendEmail(invoiceId),
    onSuccess: (res) => {
      setEmailError(null);
      showToast(res.message || 'Invoice email queued for delivery.', 'success');
    },
    onError: (err) => setEmailError(extractApiErrorMessage(err, 'Failed to email invoice copy')),
  });

  const handleDownloadPdf = async (idToDownload: number, invoiceNo: string) => {
    setPdfError(null);
    setIsDownloadingPdf(true);
    try {
      const { blob, filename } = await billingApi.downloadPdf(idToDownload, invoiceNo);
      triggerBrowserDownload(blob, filename);
    } catch (err) {
      setPdfError(await extractDownloadErrorMessage(err));
    } finally {
      setIsDownloadingPdf(false);
    }
  };

  if (invoiceQuery.isLoading) {
    return (
      <Container fluid="xl" className="py-4 px-3 px-lg-4">
        <Loader variant="cards" rows={2} label="Loading invoice..." />
      </Container>
    );
  }

  if (invoiceQuery.error || !invoiceQuery.data) {
    return (
      <Container fluid="xl" className="py-4 px-3 px-lg-4">
        <ErrorAlert
          message={extractApiErrorMessage(invoiceQuery.error, 'Invoice not found')}
          onRetry={() => invoiceQuery.refetch()}
        />
        <Link to="/invoices" className="btn btn-outline-secondary btn-sm">
          Back to Invoices
        </Link>
      </Container>
    );
  }

  const inv = invoiceQuery.data;
  const isStaff = user?.role === 'RECEPTIONIST' || user?.role === 'ADMIN';
  const receptionistLimit = Number((inv.consultationFee * 0.2).toFixed(2));

  return (
    <Container fluid="xl" className="py-4 px-3 px-lg-4">
      <div className="mb-3 d-flex flex-wrap justify-content-between align-items-center gap-2">
        <Link
          to="/invoices"
          className="text-decoration-none small d-inline-flex align-items-center gap-1"
        >
          <ArrowLeft size={14} aria-hidden="true" />
          <span>Back to Invoices</span>
        </Link>
        <div className="d-flex flex-wrap gap-2">
          <Button
            type="button"
            variant="outline-primary"
            size="sm"
            disabled={isDownloadingPdf}
            onClick={() => handleDownloadPdf(inv.id, inv.invoiceNo)}
            className="d-inline-flex align-items-center gap-1"
          >
            {isDownloadingPdf ? (
              <Spinner animation="border" size="sm" aria-hidden="true" />
            ) : (
              <Download size={14} aria-hidden="true" />
            )}
            <span>{isDownloadingPdf ? 'Downloading...' : 'Download PDF'}</span>
          </Button>
          {isStaff && (
            <Button
              type="button"
              variant="outline-secondary"
              size="sm"
              disabled={resendEmailMutation.isPending}
              onClick={() => resendEmailMutation.mutate()}
              className="d-inline-flex align-items-center gap-1"
            >
              {resendEmailMutation.isPending ? (
                <Spinner animation="border" size="sm" aria-hidden="true" />
              ) : (
                <Mail size={14} aria-hidden="true" />
              )}
              <span>{resendEmailMutation.isPending ? 'Sending...' : 'Email me a copy'}</span>
            </Button>
          )}
        </div>
      </div>

      <ErrorAlert message={pdfError} />
      <ErrorAlert message={emailError} />

      <Row className="g-4">
        <Col lg={6}>
          <Card className="mb-4">
            <Card.Header className="d-flex justify-content-between align-items-center py-3 px-4">
              <h1 className="h5 fw-bold mb-0 d-flex align-items-center gap-2">
                <Receipt size={18} className="text-primary" aria-hidden="true" />
                <span>Invoice {inv.invoiceNo}</span>
              </h1>
              <StatusBadge status={inv.status} />
            </Card.Header>
            <ListGroup variant="flush">
              <ListGroup.Item className="px-4 py-3 d-flex justify-content-between">
                <span className="text-muted">Appointment</span>
                <Link to={`/appointments/${inv.appointmentId}`} className="fw-semibold">
                  #{inv.appointmentId}
                </Link>
              </ListGroup.Item>
              <ListGroup.Item className="px-4 py-3 d-flex justify-content-between">
                <span className="text-muted">Patient / Doctor</span>
                <span>
                  Patient #{inv.patientId} · Doctor #{inv.doctorId}
                </span>
              </ListGroup.Item>
              <ListGroup.Item className="px-4 py-3 d-flex justify-content-between">
                <span className="text-muted">Consultation Fee</span>
                <span>{formatCurrency(inv.consultationFee)}</span>
              </ListGroup.Item>
              <ListGroup.Item className="px-4 py-3 d-flex justify-content-between">
                <span className="text-muted">
                  Discount
                  {inv.discountApprovedBy && (
                    <span className="small ms-1">(Admin #{inv.discountApprovedBy})</span>
                  )}
                </span>
                <span className="text-success">-{formatCurrency(inv.discountAmount)}</span>
              </ListGroup.Item>
              <ListGroup.Item className="px-4 py-3 d-flex justify-content-between">
                <span className="text-muted">Tax</span>
                <span>+{formatCurrency(inv.taxAmount)}</span>
              </ListGroup.Item>
              <ListGroup.Item className="px-4 py-3 d-flex justify-content-between align-items-center bg-body-tertiary">
                <span className="fw-bold fs-5">Total Amount</span>
                <span className="fw-bold fs-4 text-primary">
                  {formatCurrency(inv.totalAmount)}
                </span>
              </ListGroup.Item>
            </ListGroup>
          </Card>

          <Card>
            <Card.Header className="fw-semibold py-3 px-4">Payment History</Card.Header>
            <Card.Body className="p-0">
              <div className="md-table-wrap">
                <Table size="sm" hover className="md-table align-middle">
                  <thead>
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
                        <td className="fw-medium">{p.method}</td>
                        <td className="fw-semibold">{formatCurrency(p.amount)}</td>
                        <td>{p.transactionRef || '—'}</td>
                        <td className="small text-muted">
                          {p.paidAt.replace('T', ' ').slice(0, 19)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </Table>
              </div>
              {inv.payments.length === 0 && (
                <EmptyState
                  icon={<Receipt size={22} />}
                  title="No payments recorded"
                  message="Completed payments will appear here with reference and timestamp."
                />
              )}
            </Card.Body>
          </Card>
        </Col>

        {isStaff && inv.status === 'PENDING' && (
          <Col lg={6} className="d-flex flex-column gap-4">
            <Card>
              <Card.Header className="fw-semibold py-3 px-4 d-flex align-items-center gap-2">
                <Percent size={16} className="text-primary" aria-hidden="true" />
                <span>Apply Discount</span>
              </Card.Header>
              <Card.Body className="p-4">
                <ErrorAlert message={discountError} />
                {user?.role === 'RECEPTIONIST' && (
                  <p className="small text-muted mb-3">
                    Receptionist limit: up to 20% ({formatCurrency(receptionistLimit)}). Higher
                    discounts require Admin approval.
                  </p>
                )}
                <Form
                  onSubmit={discountForm.handleSubmit((v) => discountMutation.mutate(v))}
                  noValidate
                >
                  <Form.Label htmlFor="discountAmountInput" className="small fw-semibold">
                    Discount Amount (INR)
                  </Form.Label>
                  <div className="d-flex gap-2 align-items-start">
                    <div className="flex-grow-1">
                      <Form.Control
                        id="discountAmountInput"
                        type="number"
                        step="0.01"
                        isInvalid={Boolean(discountForm.formState.errors.discountAmount)}
                        {...discountForm.register('discountAmount')}
                      />
                      <Form.Control.Feedback type="invalid">
                        {discountForm.formState.errors.discountAmount?.message}
                      </Form.Control.Feedback>
                    </div>
                    <Button
                      type="submit"
                      variant="outline-primary"
                      disabled={discountMutation.isPending}
                      className="d-inline-flex align-items-center gap-1"
                    >
                      {discountMutation.isPending && (
                        <Spinner animation="border" size="sm" aria-hidden="true" />
                      )}
                      <span>{discountMutation.isPending ? 'Updating...' : 'Apply'}</span>
                    </Button>
                  </div>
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
