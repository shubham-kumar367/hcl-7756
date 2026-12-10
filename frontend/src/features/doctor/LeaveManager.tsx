import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Button, Card, Col, Form, Row, Table } from 'react-bootstrap';
import { z } from 'zod';
import { schedulingApi } from '../../api/schedulingApi';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { todayIsoDate } from '../../utils/dateUtils';

const leaveSchema = z.object({
  leaveDate: z.string().min(1, 'Leave date is required'),
  reason: z.string().max(150).optional(),
});

type LeaveFormValues = z.infer<typeof leaveSchema>;

export function LeaveManager({ doctorId }: { doctorId: number }) {
  const queryClient = useQueryClient();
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
      queryClient.invalidateQueries({ queryKey: ['leaves', doctorId] });
      queryClient.invalidateQueries({ queryKey: ['slots', doctorId] });
    },
    onError: (err) => setFormError(extractApiErrorMessage(err, 'Failed to mark leave day')),
  });

  const deleteMutation = useMutation({
    mutationFn: (leaveId: number) => schedulingApi.deleteLeave(doctorId, leaveId),
    onSuccess: () => {
      setFormError(null);
      queryClient.invalidateQueries({ queryKey: ['leaves', doctorId] });
      queryClient.invalidateQueries({ queryKey: ['slots', doctorId] });
    },
    onError: (err) => setFormError(extractApiErrorMessage(err, 'Failed to delete leave')),
  });

  return (
    <Card className="border-0 shadow-sm h-100">
      <Card.Header className="bg-white fw-semibold">Leave Days</Card.Header>
      <Card.Body>
        <ErrorAlert message={formError} />

        <Form onSubmit={handleSubmit((v) => addMutation.mutate(v))} className="mb-4">
          <Row className="g-2 align-items-end">
            <Col sm={5}>
              <Form.Label className="small">Leave Date</Form.Label>
              <Form.Control
                type="date"
                min={todayIsoDate()}
                isInvalid={Boolean(errors.leaveDate)}
                {...register('leaveDate')}
              />
            </Col>
            <Col sm={7}>
              <Form.Label className="small">Reason (optional)</Form.Label>
              <Form.Control
                type="text"
                placeholder="Medical conference"
                {...register('reason')}
              />
            </Col>
          </Row>
          <Button
            type="submit"
            variant="warning"
            size="sm"
            className="mt-2"
            disabled={addMutation.isPending}
          >
            {addMutation.isPending ? 'Saving...' : 'Mark Leave Day'}
          </Button>
        </Form>

        {leavesQuery.isLoading ? (
          <Loader label="Loading leave days..." />
        ) : (
          <Table size="sm" hover responsive className="mb-0 align-middle">
            <thead className="table-light">
              <tr>
                <th>Date</th>
                <th>Reason</th>
                <th className="text-end">Action</th>
              </tr>
            </thead>
            <tbody>
              {leavesQuery.data?.map((item) => (
                <tr key={item.id}>
                  <td>{item.leaveDate}</td>
                  <td>{item.reason || '—'}</td>
                  <td className="text-end">
                    <Button
                      size="sm"
                      variant="outline-danger"
                      disabled={deleteMutation.isPending}
                      onClick={() => deleteMutation.mutate(item.id)}
                    >
                      Remove
                    </Button>
                  </td>
                </tr>
              ))}
              {leavesQuery.data?.length === 0 && (
                <tr>
                  <td colSpan={3} className="text-center text-muted py-3">
                    No leave days marked.
                  </td>
                </tr>
              )}
            </tbody>
          </Table>
        )}
      </Card.Body>
    </Card>
  );
}
