import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { CalendarClock, Plus, Trash2 } from 'lucide-react';
import { Button, Card, Col, Form, Row, Spinner, Table } from 'react-bootstrap';
import { z } from 'zod';
import { schedulingApi } from '../../api/schedulingApi';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { EmptyState } from '../../components/EmptyState';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { useToast } from '../../components/ToastContext';
import { DAYS_OF_WEEK, dayOfWeekLabel } from '../../utils/dateUtils';

const availabilitySchema = z.object({
  dayOfWeek: z.coerce.number().int().min(1).max(7),
  startTime: z.string().min(1, 'Start time is required'),
  endTime: z.string().min(1, 'End time is required'),
  slotMinutes: z.coerce.number().int().min(5, 'Min 5 minutes').max(120, 'Max 120 minutes'),
});

type AvailabilityFormValues = z.infer<typeof availabilitySchema>;

export function AvailabilityEditor({ doctorId }: { doctorId: number }) {
  const queryClient = useQueryClient();
  const { showToast } = useToast();
  const [formError, setFormError] = useState<string | null>(null);

  const availabilityQuery = useQuery({
    queryKey: ['availability', doctorId],
    queryFn: () => schedulingApi.getAvailability(doctorId),
  });

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<AvailabilityFormValues>({
    resolver: zodResolver(availabilitySchema),
    defaultValues: {
      dayOfWeek: 1,
      startTime: '09:00',
      endTime: '13:00',
      slotMinutes: 30,
    },
  });

  const addMutation = useMutation({
    mutationFn: (values: AvailabilityFormValues) => schedulingApi.addAvailability(doctorId, values),
    onSuccess: () => {
      setFormError(null);
      showToast('Availability window added.', 'success');
      queryClient.invalidateQueries({ queryKey: ['availability', doctorId] });
      queryClient.invalidateQueries({ queryKey: ['slots', doctorId] });
    },
    onError: (err) => setFormError(extractApiErrorMessage(err, 'Failed to add availability')),
  });

  const deleteMutation = useMutation({
    mutationFn: (availabilityId: number) =>
      schedulingApi.deleteAvailability(doctorId, availabilityId),
    onSuccess: () => {
      setFormError(null);
      showToast('Availability window removed.', 'info');
      queryClient.invalidateQueries({ queryKey: ['availability', doctorId] });
      queryClient.invalidateQueries({ queryKey: ['slots', doctorId] });
    },
    onError: (err) => setFormError(extractApiErrorMessage(err, 'Failed to delete availability')),
  });

  return (
    <Card className="h-100">
      <Card.Header className="fw-semibold py-3 px-4 d-flex align-items-center gap-2">
        <CalendarClock size={17} className="text-primary" aria-hidden="true" />
        <span>Weekly Availability</span>
      </Card.Header>
      <Card.Body className="p-4">
        <ErrorAlert message={formError} />

        <Form onSubmit={handleSubmit((v) => addMutation.mutate(v))} className="mb-4" noValidate>
          <Row className="g-2 align-items-end">
            <Col sm={4}>
              <Form.Group controlId="availDay">
                <Form.Label className="small fw-semibold">Day</Form.Label>
                <Form.Select {...register('dayOfWeek')}>
                  {DAYS_OF_WEEK.map((d) => (
                    <option key={d.value} value={d.value}>
                      {d.label}
                    </option>
                  ))}
                </Form.Select>
              </Form.Group>
            </Col>
            <Col sm={3}>
              <Form.Group controlId="availStart">
                <Form.Label className="small fw-semibold">Start</Form.Label>
                <Form.Control
                  type="time"
                  isInvalid={Boolean(errors.startTime)}
                  {...register('startTime')}
                />
                <Form.Control.Feedback type="invalid">
                  {errors.startTime?.message}
                </Form.Control.Feedback>
              </Form.Group>
            </Col>
            <Col sm={3}>
              <Form.Group controlId="availEnd">
                <Form.Label className="small fw-semibold">End</Form.Label>
                <Form.Control
                  type="time"
                  isInvalid={Boolean(errors.endTime)}
                  {...register('endTime')}
                />
                <Form.Control.Feedback type="invalid">
                  {errors.endTime?.message}
                </Form.Control.Feedback>
              </Form.Group>
            </Col>
            <Col sm={2}>
              <Form.Group controlId="availMinutes">
                <Form.Label className="small fw-semibold">Mins</Form.Label>
                <Form.Control
                  type="number"
                  isInvalid={Boolean(errors.slotMinutes)}
                  {...register('slotMinutes')}
                />
                <Form.Control.Feedback type="invalid">
                  {errors.slotMinutes?.message}
                </Form.Control.Feedback>
              </Form.Group>
            </Col>
          </Row>
          <Button
            type="submit"
            variant="primary"
            size="sm"
            className="mt-3 d-inline-flex align-items-center gap-1"
            disabled={addMutation.isPending}
          >
            {addMutation.isPending ? (
              <Spinner animation="border" size="sm" aria-hidden="true" />
            ) : (
              <Plus size={15} aria-hidden="true" />
            )}
            <span>{addMutation.isPending ? 'Adding...' : 'Add Window'}</span>
          </Button>
        </Form>

        {availabilityQuery.isLoading ? (
          <Loader variant="table" rows={3} label="Loading schedule..." />
        ) : (
          <div className="md-table-wrap border rounded">
            <Table size="sm" hover className="md-table align-middle">
              <thead>
                <tr>
                  <th>Day</th>
                  <th>Hours</th>
                  <th>Slot</th>
                  <th className="text-end">Action</th>
                </tr>
              </thead>
              <tbody>
                {availabilityQuery.data?.map((item) => (
                  <tr key={item.id}>
                    <td className="fw-medium">{dayOfWeekLabel(item.dayOfWeek)}</td>
                    <td>
                      {item.startTime.slice(0, 5)} – {item.endTime.slice(0, 5)}
                    </td>
                    <td>{item.slotMinutes} min</td>
                    <td className="text-end">
                      <Button
                        size="sm"
                        variant="outline-danger"
                        disabled={deleteMutation.isPending}
                        onClick={() => deleteMutation.mutate(item.id)}
                        aria-label={`Remove availability for ${dayOfWeekLabel(item.dayOfWeek)}`}
                        className="d-inline-flex align-items-center gap-1"
                      >
                        <Trash2 size={13} aria-hidden="true" />
                        <span>Remove</span>
                      </Button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </Table>
            {availabilityQuery.data?.length === 0 && (
              <EmptyState
                icon={<CalendarClock size={22} />}
                title="No availability configured"
                message="Add a consultation window above to generate open booking slots."
              />
            )}
          </div>
        )}
      </Card.Body>
    </Card>
  );
}
