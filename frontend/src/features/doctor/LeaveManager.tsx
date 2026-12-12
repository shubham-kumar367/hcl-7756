import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { CalendarOff, Plus, Trash2 } from 'lucide-react';
import { Button, Card, Col, Form, Row, Spinner, Table } from 'react-bootstrap';
import { z } from 'zod';
import { schedulingApi } from '../../api/schedulingApi';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { EmptyState } from '../../components/EmptyState';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { useToast } from '../../components/ToastContext';
import { todayIsoDate } from '../../utils/dateUtils';

const leaveSchema = z.object({
  leaveDate: z.string().min(1, 'Leave date is required'),
  reason: z.string().max(150).optional(),
});

type LeaveFormValues = z.infer<typeof leaveSchema>;

export function LeaveManager({ doctorId }: { doctorId: number }) {
  const queryClient = useQueryClient();
  const { showToast } = useToast();
  const [formError, setFormError] = useState<string | null>(null);

  const leavesQuery = useQuery({
    queryKey: ['leaves', doctorId],
    queryFn: () => schedulingApi.getLeaves(doctorId),
  });

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<LeaveFormValues>({
    resolver: zodResolver(leaveSchema),
    defaultValues: { leaveDate: todayIsoDate() },
  });

  const addMutation = useMutation({
    mutationFn: (values: LeaveFormValues) => schedulingApi.addLeave(doctorId, values),
    onSuccess: () => {
      setFormError(null);
      reset({ leaveDate: todayIsoDate(), reason: '' });
      showToast('Leave day marked.', 'success');
      queryClient.invalidateQueries({ queryKey: ['leaves', doctorId] });
      queryClient.invalidateQueries({ queryKey: ['slots', doctorId] });
    },
    onError: (err) => setFormError(extractApiErrorMessage(err, 'Failed to mark leave day')),
  });

  const deleteMutation = useMutation({
    mutationFn: (leaveId: number) => schedulingApi.deleteLeave(doctorId, leaveId),
    onSuccess: () => {
      setFormError(null);
      showToast('Leave day removed.', 'info');
      queryClient.invalidateQueries({ queryKey: ['leaves', doctorId] });
      queryClient.invalidateQueries({ queryKey: ['slots', doctorId] });
    },
    onError: (err) => setFormError(extractApiErrorMessage(err, 'Failed to delete leave')),
  });

  return (
    <Card className="h-100">
      <Card.Header className="fw-semibold py-3 px-4 d-flex align-items-center gap-2">
        <CalendarOff size={17} className="text-warning" aria-hidden="true" />
        <span>Leave Days</span>
      </Card.Header>
      <Card.Body className="p-4">
        <ErrorAlert message={formError} />

        <Form onSubmit={handleSubmit((v) => addMutation.mutate(v))} className="mb-4" noValidate>
          <Row className="g-2 align-items-end">
            <Col sm={5}>
              <Form.Group controlId="leaveDateInput">
                <Form.Label className="small fw-semibold">Leave Date</Form.Label>
                <Form.Control
                  type="date"
                  min={todayIsoDate()}
                  isInvalid={Boolean(errors.leaveDate)}
                  {...register('leaveDate')}
                />
                <Form.Control.Feedback type="invalid">
                  {errors.leaveDate?.message}
                </Form.Control.Feedback>
              </Form.Group>
            </Col>
            <Col sm={7}>
              <Form.Group controlId="leaveReasonInput">
                <Form.Label className="small fw-semibold">Reason (optional)</Form.Label>
                <Form.Control
                  type="text"
                  placeholder="Medical conference"
                  {...register('reason')}
                />
              </Form.Group>
            </Col>
          </Row>
          <Button
            type="submit"
            variant="warning"
            size="sm"
            className="mt-3 d-inline-flex align-items-center gap-1"
            disabled={addMutation.isPending}
          >
            {addMutation.isPending ? (
              <Spinner animation="border" size="sm" aria-hidden="true" />
            ) : (
              <Plus size={15} aria-hidden="true" />
            )}
            <span>{addMutation.isPending ? 'Saving...' : 'Mark Leave Day'}</span>
          </Button>
        </Form>

        {leavesQuery.isLoading ? (
          <Loader variant="table" rows={3} label="Loading leave days..." />
        ) : (
          <div className="md-table-wrap border rounded">
            <Table size="sm" hover className="md-table align-middle">
              <thead>
                <tr>
                  <th>Date</th>
                  <th>Reason</th>
                  <th className="text-end">Action</th>
                </tr>
              </thead>
              <tbody>
                {leavesQuery.data?.map((item) => (
                  <tr key={item.id}>
                    <td className="fw-medium">{item.leaveDate}</td>
                    <td>{item.reason || '—'}</td>
                    <td className="text-end">
                      <Button
                        size="sm"
                        variant="outline-danger"
                        disabled={deleteMutation.isPending}
                        onClick={() => deleteMutation.mutate(item.id)}
                        aria-label={`Remove leave on ${item.leaveDate}`}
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
            {leavesQuery.data?.length === 0 && (
              <EmptyState
                icon={<CalendarOff size={22} />}
                title="No leave days marked"
                message="Block upcoming dates here when the doctor is unavailable."
              />
            )}
          </div>
        )}
      </Card.Body>
    </Card>
  );
}
