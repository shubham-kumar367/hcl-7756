import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { CalendarCheck, CheckCircle2 } from 'lucide-react';
import { Alert, Button, Card, Col, Form, Row, Spinner } from 'react-bootstrap';
import { useNavigate } from 'react-router-dom';
import { z } from 'zod';
import { appointmentApi } from '../../api/appointmentApi';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { useAuth } from '../../auth/useAuth';
import { ErrorAlert } from '../../components/ErrorAlert';
import { useToast } from '../../components/ToastContext';
import { Doctor, Slot } from '../../types';
import { formatCurrency } from '../../utils/currency';
import { formatSlotTime } from '../../utils/dateUtils';

const bookingSchema = z.object({
  patientId: z.string().optional(),
  reason: z.string().max(255, 'Reason must not exceed 255 characters').optional(),
});

type BookingFormValues = z.infer<typeof bookingSchema>;

interface BookingFormProps {
  doctor: Doctor;
  slot: Slot;
  selectedDate: string;
}

export function BookingForm({ doctor, slot, selectedDate }: BookingFormProps) {
  const { user } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [serverError, setServerError] = useState<string | null>(null);

  const isStaff = user?.role === 'RECEPTIONIST' || user?.role === 'ADMIN';
  const canBook = user?.role === 'PATIENT' || isStaff;

  const patientsQuery = useQuery({
    queryKey: ['patients-list'],
    queryFn: () => appointmentApi.searchPatients(),
    enabled: isStaff,
  });

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<BookingFormValues>({
    resolver: zodResolver(bookingSchema),
  });

  const bookMutation = useMutation({
    mutationFn: appointmentApi.book,
    onSuccess: (created) => {
      queryClient.invalidateQueries({ queryKey: ['slots', doctor.id] });
      queryClient.invalidateQueries({ queryKey: ['appointments'] });
      showToast(`Appointment ${created.appointmentNo} booked.`, 'success');
      navigate(`/appointments/${created.id}`);
    },
    onError: (err) => {
      setServerError(extractApiErrorMessage(err, 'Failed to book appointment'));
      queryClient.invalidateQueries({ queryKey: ['slots', doctor.id] });
    },
  });

  if (!canBook) {
    return (
      <Alert variant="warning" className="mt-4 mb-0">
        Doctors cannot book appointments. Sign in as a Patient, Receptionist, or Admin to book.
      </Alert>
    );
  }

  const onSubmit = (values: BookingFormValues) => {
    setServerError(null);
    if (isStaff && !values.patientId) {
      setServerError('Please select a patient');
      return;
    }

    bookMutation.mutate({
      doctorId: doctor.id,
      patientId: isStaff && values.patientId ? Number(values.patientId) : undefined,
      slotStart: slot.slotStart,
      reason: values.reason || undefined,
    });
  };

  return (
    <Card className="mt-4 border-primary">
      <Card.Header className="d-flex align-items-center gap-2 fw-semibold py-3 px-4">
        <CalendarCheck size={17} className="text-primary" aria-hidden="true" />
        <span>Booking Summary &amp; Confirmation</span>
      </Card.Header>
      <Card.Body className="p-4">
        <ErrorAlert message={serverError} />

        <Row className="g-3 mb-4 p-3 rounded border bg-body-tertiary small">
          <Col md={4}>
            <div className="text-muted">Doctor</div>
            <div className="fw-semibold">
              {doctor.fullName} ({doctor.specialization})
            </div>
          </Col>
          <Col md={4}>
            <div className="text-muted">Scheduled Slot</div>
            <div className="fw-semibold">
              {selectedDate} · {formatSlotTime(slot.slotStart)} – {formatSlotTime(slot.slotEnd)}
            </div>
          </Col>
          <Col md={4}>
            <div className="text-muted">Consultation Fee (Snapshot)</div>
            <div className="fw-bold text-primary">{formatCurrency(doctor.consultationFee)}</div>
          </Col>
        </Row>

        <Form onSubmit={handleSubmit(onSubmit)} noValidate>
          {isStaff && (
            <Form.Group className="mb-3" controlId="bookingPatientId">
              <Form.Label className="small fw-semibold">Select Patient</Form.Label>
              <Form.Select {...register('patientId')}>
                <option value="">-- Choose a patient --</option>
                {patientsQuery.data?.content.map((p) => (
                  <option key={p.id} value={p.id}>
                    #{p.id} — {p.fullName} ({p.email})
                  </option>
                ))}
              </Form.Select>
            </Form.Group>
          )}

          <Form.Group className="mb-4" controlId="bookingReason">
            <Form.Label className="small fw-semibold">Visit Reason (optional)</Form.Label>
            <Form.Control
              type="text"
              placeholder="e.g. Routine consultation or fever"
              isInvalid={Boolean(errors.reason)}
              {...register('reason')}
            />
            <Form.Control.Feedback type="invalid">{errors.reason?.message}</Form.Control.Feedback>
            <Form.Text className="text-muted">Up to 255 characters.</Form.Text>
          </Form.Group>

          <Button
            type="submit"
            variant="primary"
            disabled={bookMutation.isPending}
            className="d-inline-flex align-items-center gap-2"
          >
            {bookMutation.isPending ? (
              <>
                <Spinner animation="border" size="sm" aria-hidden="true" />
                <span>Booking...</span>
              </>
            ) : (
              <>
                <CheckCircle2 size={16} aria-hidden="true" />
                <span>Confirm &amp; Book Appointment</span>
              </>
            )}
          </Button>
        </Form>
      </Card.Body>
    </Card>
  );
}
