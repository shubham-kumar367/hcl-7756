import { useEffect, useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { CreditCard } from 'lucide-react';
import { Button, Card, Col, Form, Row, Spinner } from 'react-bootstrap';
import { z } from 'zod';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { billingApi } from '../../api/billingApi';
import { ErrorAlert } from '../../components/ErrorAlert';
import { useToast } from '../../components/ToastContext';
import { Invoice } from '../../types';
import { formatCurrency } from '../../utils/currency';

const paymentSchema = z.object({
  amount: z.coerce.number().positive('Amount must be positive'),
  method: z.enum(['CASH', 'CARD', 'UPI']),
  transactionRef: z.string().max(60, 'Max 60 characters').optional(),
});

type PaymentFormValues = z.infer<typeof paymentSchema>;

export function PaymentForm({ invoice }: { invoice: Invoice }) {
  const queryClient = useQueryClient();
  const { showToast } = useToast();
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<PaymentFormValues>({
    resolver: zodResolver(paymentSchema),
    defaultValues: {
      amount: invoice.totalAmount,
      method: 'UPI',
      transactionRef: '',
    },
  });

  useEffect(() => {
    reset({
      amount: invoice.totalAmount,
      method: 'UPI',
      transactionRef: '',
    });
  }, [invoice.totalAmount, reset]);

  const payMutation = useMutation({
    mutationFn: (values: PaymentFormValues) => billingApi.recordPayment(invoice.id, values),
    onSuccess: () => {
      setServerError(null);
      showToast('Payment recorded successfully.', 'success');
      queryClient.invalidateQueries({ queryKey: ['invoice', invoice.id] });
      queryClient.invalidateQueries({ queryKey: ['invoices'] });
    },
    onError: (err) => setServerError(extractApiErrorMessage(err, 'Failed to record payment')),
  });

  return (
    <Card className="border-success">
      <Card.Header className="fw-semibold py-3 px-4 d-flex align-items-center gap-2">
        <CreditCard size={17} className="text-success" aria-hidden="true" />
        <span>Record Payment</span>
      </Card.Header>
      <Card.Body className="p-4">
        <ErrorAlert message={serverError} />
        <p className="small text-muted mb-3">
          Exact full payment required: <strong>{formatCurrency(invoice.totalAmount)}</strong>
        </p>

        <Form onSubmit={handleSubmit((v) => payMutation.mutate(v))} noValidate>
          <Row className="g-3 mb-3">
            <Col sm={6}>
              <Form.Group controlId="paymentAmountInput">
                <Form.Label className="small fw-semibold">Amount (INR)</Form.Label>
                <Form.Control
                  type="number"
                  step="0.01"
                  isInvalid={Boolean(errors.amount)}
                  {...register('amount')}
                />
                <Form.Control.Feedback type="invalid">{errors.amount?.message}</Form.Control.Feedback>
              </Form.Group>
            </Col>
            <Col sm={6}>
              <Form.Group controlId="paymentMethodSelect">
                <Form.Label className="small fw-semibold">Payment Method</Form.Label>
                <Form.Select {...register('method')}>
                  <option value="UPI">UPI</option>
                  <option value="CARD">CARD</option>
                  <option value="CASH">CASH</option>
                </Form.Select>
              </Form.Group>
            </Col>
          </Row>

          <Form.Group className="mb-4" controlId="paymentTxRefInput">
            <Form.Label className="small fw-semibold">Transaction Reference (optional)</Form.Label>
            <Form.Control
              type="text"
              placeholder="e.g. UPI-REF-12345"
              isInvalid={Boolean(errors.transactionRef)}
              {...register('transactionRef')}
            />
            <Form.Control.Feedback type="invalid">
              {errors.transactionRef?.message}
            </Form.Control.Feedback>
          </Form.Group>

          <Button
            type="submit"
            variant="success"
            disabled={payMutation.isPending}
            className="d-inline-flex align-items-center gap-2"
          >
            {payMutation.isPending ? (
              <>
                <Spinner animation="border" size="sm" aria-hidden="true" />
                <span>Recording...</span>
              </>
            ) : (
              <>
                <CreditCard size={16} aria-hidden="true" />
                <span>Record Payment</span>
              </>
            )}
          </Button>
        </Form>
      </Card.Body>
    </Card>
  );
}
