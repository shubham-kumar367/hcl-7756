import { useEffect, useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Button, Card, Col, Form, Row } from 'react-bootstrap';
import { z } from 'zod';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { billingApi } from '../../api/billingApi';
import { ErrorAlert } from '../../components/ErrorAlert';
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
      queryClient.invalidateQueries({ queryKey: ['invoice', invoice.id] });
      queryClient.invalidateQueries({ queryKey: ['invoices'] });
    },
    onError: (err) => setServerError(extractApiErrorMessage(err, 'Failed to record payment')),
  });

  return (
    <Card className="border-success shadow-sm">
      <Card.Header className="bg-success text-white fw-semibold">Record Payment</Card.Header>
      <Card.Body>
        <ErrorAlert message={serverError} />
        <p className="small text-muted mb-3">
          Exact full payment required: <strong>{formatCurrency(invoice.totalAmount)}</strong>
        </p>

        <Form onSubmit={handleSubmit((v) => payMutation.mutate(v))} noValidate>
          <Row className="g-2 mb-3">
            <Col sm={6}>
              <Form.Label className="small">Amount (INR)</Form.Label>
              <Form.Control
                type="number"
                step="0.01"
                isInvalid={Boolean(errors.amount)}
                {...register('amount')}
              />
              <Form.Control.Feedback type="invalid">{errors.amount?.message}</Form.Control.Feedback>
            </Col>
            <Col sm={6}>
              <Form.Label className="small">Payment Method</Form.Label>
              <Form.Select {...register('method')}>
                <option value="UPI">UPI</option>
                <option value="CARD">CARD</option>
                <option value="CASH">CASH</option>
              </Form.Select>
            </Col>
          </Row>

          <Form.Group className="mb-3">
            <Form.Label className="small">Transaction Reference (optional)</Form.Label>
            <Form.Control
              type="text"
              placeholder="e.g. UPI-REF-12345"
              isInvalid={Boolean(errors.transactionRef)}
              {...register('transactionRef')}
            />
          </Form.Group>

          <Button type="submit" variant="success" disabled={payMutation.isPending}>
            {payMutation.isPending ? 'Recording...' : 'Record Payment'}
          </Button>
        </Form>
      </Card.Body>
    </Card>
  );
}
