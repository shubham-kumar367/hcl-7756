import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Edit3, History, Star, Trash2 } from 'lucide-react';
import { Alert, Button, Card, Col, Container, ListGroup, Row, Table } from 'react-bootstrap';
import { Link, useParams } from 'react-router-dom';
import { appointmentApi } from '../../api/appointmentApi';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { feedbackApi } from '../../api/feedbackApi';
import { useAuth } from '../../auth/useAuth';
import { ConfirmModal } from '../../components/ConfirmModal';
import { EmptyState } from '../../components/EmptyState';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { StarRating } from '../../components/StarRating';
import { StatusBadge } from '../../components/StatusBadge';
import { useToast } from '../../components/ToastContext';
import { formatCurrency } from '../../utils/currency';
import { formatSlotTime } from '../../utils/dateUtils';
import { FeedbackModal } from './FeedbackModal';
import { StatusActions } from './StatusActions';

export function AppointmentDetail() {
  const { id } = useParams<{ id: string }>();
  const appointmentId = Number(id);
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const { showToast } = useToast();

  const [showFeedbackModal, setShowFeedbackModal] = useState(false);
  const [editingFeedback, setEditingFeedback] = useState(false);
  const [showDeleteConfirm, setShowDeleteConfirm] = useState(false);
  const [feedbackError, setFeedbackError] = useState<string | null>(null);

  const canViewHistory =
    user?.role === 'DOCTOR' || user?.role === 'RECEPTIONIST' || user?.role === 'ADMIN';

  const apptQuery = useQuery({
    queryKey: ['appointment', appointmentId],
    queryFn: () => appointmentApi.getById(appointmentId),
    enabled: Number.isFinite(appointmentId) && appointmentId > 0,
  });

  const historyQuery = useQuery({
    queryKey: ['appointment-history', appointmentId],
    queryFn: () => appointmentApi.getHistory(appointmentId),
    enabled: canViewHistory && Number.isFinite(appointmentId) && appointmentId > 0,
  });

  const shouldFetchFeedback = Boolean(
    apptQuery.data && (apptQuery.data.feedbackSubmitted || canViewHistory) && apptQuery.data.status === 'COMPLETED'
  );

  const feedbackQuery = useQuery({
    queryKey: ['appointment-feedback', appointmentId],
    queryFn: () => feedbackApi.getAppointmentFeedback(appointmentId),
    enabled: shouldFetchFeedback,
    retry: false,
  });

  const deleteFeedbackMutation = useMutation({
    mutationFn: () => feedbackApi.deleteFeedback(appointmentId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['appointments'] });
      queryClient.invalidateQueries({ queryKey: ['appointment', appointmentId] });
      queryClient.removeQueries({ queryKey: ['appointment-feedback', appointmentId] });
      queryClient.invalidateQueries({ queryKey: ['doctor-rating'] });
      queryClient.invalidateQueries({ queryKey: ['doctor-ratings-bulk'] });
      queryClient.invalidateQueries({ queryKey: ['doctor-feedback'] });
      setShowDeleteConfirm(false);
      setFeedbackError(null);
      showToast('Feedback deleted.', 'info');
    },
    onError: (err) => {
      setShowDeleteConfirm(false);
      setFeedbackError(extractApiErrorMessage(err, 'Failed to delete feedback'));
    },
  });

  if (apptQuery.isLoading) {
    return (
      <Container fluid="xl" className="py-4 px-3 px-lg-4">
        <Loader variant="cards" rows={2} label="Loading appointment..." />
      </Container>
    );
  }

  if (apptQuery.error || !apptQuery.data) {
    return (
      <Container fluid="xl" className="py-4 px-3 px-lg-4">
        <ErrorAlert
          message={extractApiErrorMessage(apptQuery.error, 'Failed to load appointment')}
          onRetry={() => apptQuery.refetch()}
        />
        <Link to="/appointments" className="btn btn-outline-secondary btn-sm">
          Back to Appointments
        </Link>
      </Container>
    );
  }

  const appt = apptQuery.data;

  return (
    <Container fluid="xl" className="py-4 px-3 px-lg-4">
      <div className="mb-3">
        <Link
          to="/appointments"
          className="text-decoration-none small d-inline-flex align-items-center gap-1"
        >
          <ArrowLeft size={14} aria-hidden="true" />
          <span>Back to Appointments</span>
        </Link>
      </div>

      <Row className="g-4">
        <Col lg={6}>
          <Card className="h-100">
            <Card.Header className="d-flex justify-content-between align-items-center py-3 px-4">
              <h1 className="h5 fw-bold mb-0">Appointment {appt.appointmentNo}</h1>
              <StatusBadge status={appt.status} />
            </Card.Header>
            <ListGroup variant="flush">
              <ListGroup.Item className="px-4 py-3">
                <strong>Date:</strong> {appt.slotStart.slice(0, 10)}
              </ListGroup.Item>
              <ListGroup.Item className="px-4 py-3">
                <strong>Slot:</strong> {formatSlotTime(appt.slotStart)} –{' '}
                {formatSlotTime(appt.slotEnd)}
              </ListGroup.Item>
              <ListGroup.Item className="px-4 py-3">
                <strong>Doctor ID:</strong> #{appt.doctorId}
              </ListGroup.Item>
              <ListGroup.Item className="px-4 py-3">
                <strong>Patient ID:</strong> #{appt.patientId}
              </ListGroup.Item>
              <ListGroup.Item className="px-4 py-3">
                <strong>Fee Snapshot:</strong> {formatCurrency(appt.feeSnapshot)}
              </ListGroup.Item>
              <ListGroup.Item className="px-4 py-3">
                <strong>Reason:</strong> {appt.reason || '—'}
              </ListGroup.Item>
            </ListGroup>
            <Card.Body className="p-4">
              <StatusActions appointment={appt} />
            </Card.Body>
          </Card>
        </Col>

        <Col lg={6}>
          <div className="d-flex flex-column gap-4 h-100">
            {(appt.canGiveFeedback || appt.feedbackSubmitted || feedbackQuery.data) && (
              <Card>
                <Card.Header className="fw-semibold py-3 px-4 d-flex justify-content-between align-items-center">
                  <span className="d-inline-flex align-items-center gap-2">
                    <Star size={16} aria-hidden="true" />
                    <span>Consultation Feedback</span>
                  </span>
                  {appt.canGiveFeedback && !feedbackQuery.data && (
                    <Button
                      size="sm"
                      variant="primary"
                      className="d-inline-flex align-items-center gap-1"
                      onClick={() => {
                        setEditingFeedback(false);
                        setShowFeedbackModal(true);
                      }}
                    >
                      <Star size={14} aria-hidden="true" />
                      <span>Rate your visit</span>
                    </Button>
                  )}
                </Card.Header>
                <Card.Body className="p-4">
                  <ErrorAlert message={feedbackError} />

                  {appt.canGiveFeedback && !feedbackQuery.data ? (
                    <p className="text-muted small mb-0">
                      How was your consultation? Share a rating and optional comment to help other
                      patients.
                    </p>
                  ) : feedbackQuery.isLoading ? (
                    <Loader label="Loading feedback..." />
                  ) : feedbackQuery.data ? (
                    <div className="d-flex flex-column gap-3">
                      {user?.role === 'PATIENT' && (
                        <Alert variant="success" className="py-2 px-3 mb-0 small">
                          Thanks for your feedback!
                        </Alert>
                      )}
                      <div className="d-flex justify-content-between align-items-center flex-wrap gap-2">
                        <StarRating value={feedbackQuery.data.rating} />
                        <span className="small text-muted">
                          {feedbackQuery.data.createdAt.replace('T', ' ').slice(0, 16)}
                        </span>
                      </div>
                      <p className="mb-0 small">
                        {feedbackQuery.data.status === 'HIDDEN' &&
                        user?.role !== 'ADMIN' &&
                        user?.role !== 'PATIENT' ? (
                          <span className="text-muted fst-italic">
                            Comment hidden by clinic moderation.
                          </span>
                        ) : (
                          feedbackQuery.data.comment || (
                            <span className="text-muted">Rated without comment.</span>
                          )
                        )}
                      </p>
                      {(feedbackQuery.data.canEdit || feedbackQuery.data.canDelete) && (
                        <div className="d-flex gap-2 pt-2 border-top">
                          {feedbackQuery.data.canEdit && (
                            <Button
                              size="sm"
                              variant="outline-primary"
                              className="d-inline-flex align-items-center gap-1"
                              onClick={() => {
                                setEditingFeedback(true);
                                setShowFeedbackModal(true);
                              }}
                            >
                              <Edit3 size={14} aria-hidden="true" />
                              <span>Edit</span>
                            </Button>
                          )}
                          {feedbackQuery.data.canDelete && (
                            <Button
                              size="sm"
                              variant="outline-danger"
                              className="d-inline-flex align-items-center gap-1"
                              onClick={() => setShowDeleteConfirm(true)}
                            >
                              <Trash2 size={14} aria-hidden="true" />
                              <span>Delete</span>
                            </Button>
                          )}
                        </div>
                      )}
                    </div>
                  ) : null}
                </Card.Body>
              </Card>
            )}

            {canViewHistory && (
              <Card className="flex-grow-1">
                <Card.Header className="fw-semibold py-3 px-4 d-flex align-items-center gap-2">
                  <History size={16} aria-hidden="true" />
                  <span>Status Audit History</span>
                </Card.Header>
                <Card.Body className="p-0">
                  {historyQuery.isLoading ? (
                    <Loader variant="table" rows={3} label="Loading history..." />
                  ) : (
                    <>
                      <div className="md-table-wrap">
                        <Table size="sm" hover className="md-table align-middle">
                          <thead>
                            <tr>
                              <th>Transition</th>
                              <th>By User</th>
                              <th>Note</th>
                              <th>When</th>
                            </tr>
                          </thead>
                          <tbody>
                            {historyQuery.data?.map((h) => (
                              <tr key={h.id}>
                                <td>
                                  {h.oldStatus ? `${h.oldStatus} → ` : ''}
                                  <strong>{h.newStatus}</strong>
                                </td>
                                <td>#{h.changedBy}</td>
                                <td>{h.note || '—'}</td>
                                <td className="small text-muted">
                                  {h.changedAt.replace('T', ' ').slice(0, 19)}
                                </td>
                              </tr>
                            ))}
                          </tbody>
                        </Table>
                      </div>
                      {historyQuery.data?.length === 0 && (
                        <EmptyState
                          icon={<History size={22} />}
                          title="No status transitions yet"
                          message="Changes to this appointment status will be audited here."
                        />
                      )}
                    </>
                  )}
                </Card.Body>
              </Card>
            )}
          </div>
        </Col>
      </Row>

      <FeedbackModal
        show={showFeedbackModal}
        appointmentId={appt.id}
        appointmentNo={appt.appointmentNo}
        initialFeedback={editingFeedback ? feedbackQuery.data ?? null : null}
        onClose={() => setShowFeedbackModal(false)}
      />

      <ConfirmModal
        show={showDeleteConfirm}
        title="Delete Feedback"
        message="Delete your rating and comment for this consultation? The doctor's rating summary will be updated."
        confirmLabel="Delete Feedback"
        confirmVariant="danger"
        isSubmitting={deleteFeedbackMutation.isPending}
        onConfirm={() => deleteFeedbackMutation.mutate()}
        onCancel={() => {
          if (!deleteFeedbackMutation.isPending) {
            setShowDeleteConfirm(false);
          }
        }}
      />
    </Container>
  );
}
