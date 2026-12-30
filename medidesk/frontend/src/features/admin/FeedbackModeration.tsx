import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Eye, EyeOff, MessageSquareWarning, RotateCcw } from 'lucide-react';
import { Button, Card, Col, Container, Form, Row, Table } from 'react-bootstrap';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { doctorApi } from '../../api/doctorApi';
import { feedbackApi } from '../../api/feedbackApi';
import { ConfirmModal } from '../../components/ConfirmModal';
import { EmptyState } from '../../components/EmptyState';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { Pagination } from '../../components/Pagination';
import { StarRating } from '../../components/StarRating';
import { useToast } from '../../components/ToastContext';
import { AdminFeedback, FeedbackStatus } from '../../types';

export function FeedbackModeration() {
  const queryClient = useQueryClient();
  const { showToast } = useToast();

  const [doctorId, setDoctorId] = useState<string>('');
  const [rating, setRating] = useState<string>('');
  const [page, setPage] = useState(0);
  const [pendingAction, setPendingAction] = useState<{
    item: AdminFeedback;
    nextStatus: FeedbackStatus;
  } | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const doctorsQuery = useQuery({
    queryKey: ['admin-doctors-all-moderation'],
    queryFn: () => doctorApi.listAdminDoctors({ page: 0, size: 100 }),
  });

  const doctorNameMap = new Map<number, string>(
    (doctorsQuery.data?.content ?? []).map((d) => [d.id, d.fullName])
  );

  const feedbackQuery = useQuery({
    queryKey: ['admin-feedback', doctorId, rating, page],
    queryFn: () =>
      feedbackApi.listAdminFeedback({
        doctorId: doctorId ? Number(doctorId) : undefined,
        rating: rating ? Number(rating) : undefined,
        page,
        size: 10,
      }),
  });

  const visibilityMutation = useMutation({
    mutationFn: ({ id, status }: { id: number; status: FeedbackStatus }) =>
      feedbackApi.updateVisibility(id, status),
    onSuccess: (updated) => {
      queryClient.invalidateQueries({ queryKey: ['admin-feedback'] });
      queryClient.invalidateQueries({ queryKey: ['doctor-feedback'] });
      queryClient.invalidateQueries({ queryKey: ['appointment-feedback'] });
      setPendingAction(null);
      setActionError(null);
      showToast(
        updated.status === 'HIDDEN'
          ? `Feedback #${updated.id} hidden from public view.`
          : `Feedback #${updated.id} is visible again.`,
        'success'
      );
    },
    onError: (err) => {
      setPendingAction(null);
      setActionError(extractApiErrorMessage(err, 'Failed to update feedback visibility'));
    },
  });

  const resetFilters = () => {
    setDoctorId('');
    setRating('');
    setPage(0);
  };

  return (
    <Container fluid="xl" className="py-4 px-3 px-lg-4">
      <div className="md-page-header">
        <div>
          <h1 className="h3 fw-bold mb-1">Feedback Moderation</h1>
          <p className="text-muted small mb-0">
            Review patient consultation comments and hide or unhide inappropriate remarks. Star
            ratings continue to count toward doctor scores.
          </p>
        </div>
      </div>

      <Card className="mb-4">
        <Card.Body className="p-3">
          <Row className="g-3 align-items-end">
            <Col sm={6} md={4}>
              <Form.Label htmlFor="modDoctorFilter" className="small fw-semibold mb-1">
                Doctor
              </Form.Label>
              <Form.Select
                id="modDoctorFilter"
                value={doctorId}
                onChange={(e) => {
                  setDoctorId(e.target.value);
                  setPage(0);
                }}
              >
                <option value="">All Doctors</option>
                {doctorsQuery.data?.content.map((doc) => (
                  <option key={doc.id} value={doc.id}>
                    {doc.fullName} ({doc.specialization})
                  </option>
                ))}
              </Form.Select>
            </Col>
            <Col sm={6} md={4}>
              <Form.Label htmlFor="modRatingFilter" className="small fw-semibold mb-1">
                Star Rating
              </Form.Label>
              <Form.Select
                id="modRatingFilter"
                value={rating}
                onChange={(e) => {
                  setRating(e.target.value);
                  setPage(0);
                }}
              >
                <option value="">All Ratings</option>
                {[5, 4, 3, 2, 1].map((r) => (
                  <option key={r} value={r}>
                    {r} {r === 1 ? 'Star' : 'Stars'}
                  </option>
                ))}
              </Form.Select>
            </Col>
            <Col md={4} className="d-flex justify-content-md-end">
              {(doctorId || rating) && (
                <Button
                  variant="outline-secondary"
                  size="sm"
                  onClick={resetFilters}
                  className="d-inline-flex align-items-center gap-1"
                >
                  <RotateCcw size={14} aria-hidden="true" />
                  <span>Reset Filters</span>
                </Button>
              )}
            </Col>
          </Row>
        </Card.Body>
      </Card>

      {actionError && <ErrorAlert message={actionError} />}

      {feedbackQuery.error && (
        <ErrorAlert
          message={extractApiErrorMessage(feedbackQuery.error, 'Failed to load feedback')}
          onRetry={() => feedbackQuery.refetch()}
        />
      )}

      {feedbackQuery.isLoading ? (
        <Card>
          <Loader variant="table" rows={5} label="Loading feedback..." />
        </Card>
      ) : (
        <Card>
          <Card.Body className="p-0">
            <div className="md-table-wrap">
              <Table hover className="md-table align-middle">
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>Appt ID</th>
                    <th>Doctor</th>
                    <th>Rating</th>
                    <th>Comment</th>
                    <th>Status</th>
                    <th>Submitted</th>
                    <th className="text-end">Action</th>
                  </tr>
                </thead>
                <tbody>
                  {feedbackQuery.data?.content.map((item) => {
                    const isHidden = item.status === 'HIDDEN';
                    return (
                      <tr key={item.id}>
                        <td>#{item.id}</td>
                        <td className="fw-semibold">#{item.appointmentId}</td>
                        <td>{doctorNameMap.get(item.doctorId) || `Doctor #${item.doctorId}`}</td>
                        <td>
                          <StarRating value={item.rating} showText={false} size={14} />
                        </td>
                        <td style={{ maxWidth: '22rem' }}>
                          {item.comment || <span className="text-muted">No comment</span>}
                        </td>
                        <td>
                          <span
                            className={`md-status-badge ${
                              isHidden ? 'md-status-cancelled' : 'md-status-completed'
                            }`}
                          >
                            {item.status}
                          </span>
                        </td>
                        <td className="small text-muted">
                          {item.createdAt ? item.createdAt.replace('T', ' ').slice(0, 16) : '—'}
                        </td>
                        <td className="text-end">
                          <Button
                            size="sm"
                            variant={isHidden ? 'outline-success' : 'outline-danger'}
                            className="d-inline-flex align-items-center gap-1"
                            onClick={() =>
                              setPendingAction({
                                item,
                                nextStatus: isHidden ? 'VISIBLE' : 'HIDDEN',
                              })
                            }
                          >
                            {isHidden ? (
                              <>
                                <Eye size={14} aria-hidden="true" />
                                <span>Unhide</span>
                              </>
                            ) : (
                              <>
                                <EyeOff size={14} aria-hidden="true" />
                                <span>Hide</span>
                              </>
                            )}
                          </Button>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </Table>
            </div>
            {feedbackQuery.data?.content.length === 0 && (
              <EmptyState
                icon={<MessageSquareWarning size={24} />}
                title="No feedback found"
                message="Try clearing filters or wait for patients to review completed consultations."
                action={
                  doctorId || rating ? (
                    <Button variant="outline-primary" size="sm" onClick={resetFilters}>
                      Reset Filters
                    </Button>
                  ) : undefined
                }
              />
            )}
          </Card.Body>
        </Card>
      )}

      {feedbackQuery.data && (
        <Pagination
          page={feedbackQuery.data.number}
          totalPages={feedbackQuery.data.totalPages}
          onPageChange={setPage}
        />
      )}

      <ConfirmModal
        show={pendingAction !== null}
        title={pendingAction?.nextStatus === 'HIDDEN' ? 'Hide Comment' : 'Unhide Comment'}
        message={
          pendingAction?.nextStatus === 'HIDDEN'
            ? `Hide comment #${pendingAction.item.id} from public doctor pages? Its ${pendingAction.item.rating}-star rating will still count.`
            : `Restore comment #${pendingAction?.item.id ?? ''} to public visibility?`
        }
        confirmLabel={pendingAction?.nextStatus === 'HIDDEN' ? 'Hide Comment' : 'Unhide Comment'}
        confirmVariant={pendingAction?.nextStatus === 'HIDDEN' ? 'danger' : 'success'}
        isSubmitting={visibilityMutation.isPending}
        onConfirm={() => {
          if (pendingAction) {
            visibilityMutation.mutate({
              id: pendingAction.item.id,
              status: pendingAction.nextStatus,
            });
          }
        }}
        onCancel={() => {
          if (!visibilityMutation.isPending) {
            setPendingAction(null);
          }
        }}
      />
    </Container>
  );
}
