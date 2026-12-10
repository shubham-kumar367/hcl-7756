import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Alert, Button, Card, Form } from 'react-bootstrap';
import { useNavigate } from 'react-router-dom';
import { z } from 'zod';
import { appointmentApi } from '../../api/appointmentApi';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { useAuth } from '../../auth/useAuth';
import { ErrorAlert } from '../../components/ErrorAlert';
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
      <Card.Header className="bg-primary text-white fw-semibold">
        Confirm Appointment Booking
      </Card.Header>
      <Card.Body>
        <ErrorAlert message={serverError} />

        <div className="mb-3 small text-muted">
          <div>
            <strong>Doctor:</strong> {doctor.fullName} ({doctor.specialization})
          </div>
          <div>
            <strong>When:</strong> {selectedDate} at {formatSlotTime(slot.slotStart)} –{' '}
            {formatSlotTime(slot.slotEnd)}
          </div>
          <div>
            <strong>Consultation Fee (snapshot):</strong> {formatCurrency(doctor.consultationFee)}
          </div>
        </div>

        <Form onSubmit={handleSubmit(onSubmit)} noValidate>
          {isStaff && (
            <Form.Group className="mb-3" controlId="bookingPatientId">
              <Form.Label>Select Patient</Form.Label>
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

          <Form.Group className="mb-3" controlId="bookingReason">
            <Form.Label>Visit Reason (optional)</Form.Label>
            <Form.Control
              type="text"
              placeholder="e.g. Routine consultation or fever"
              isInvalid={Boolean(errors.reason)}
              {...register('reason')}
            />
            <Form.Control.Feedback type="invalid">
              {errors.reason?.message}
            </Form.Control.Feedback>
          </Form.Group>

          <Button type="submit" variant="primary" disabled={bookMutation.isPending}>
            {bookMutation.isPending ? 'Booking...' : 'Confirm & Book Appointment'}
          </Button>
        </Form>
      </Card.Body>
    </Card>
  );
}
