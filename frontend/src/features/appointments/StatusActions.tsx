import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CalendarClock, CheckCircle2, UserCheck, UserX, XCircle } from 'lucide-react';
import { Alert, Button, Col, Form, Modal, Row, Spinner } from 'react-bootstrap';
import { useNavigate } from 'react-router-dom';
import { appointmentApi } from '../../api/appointmentApi';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { schedulingApi } from '../../api/schedulingApi';
import { useAuth } from '../../auth/useAuth';
import { ConfirmModal } from '../../components/ConfirmModal';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { useToast } from '../../components/ToastContext';
import { Appointment, AppointmentStatus, Slot } from '../../types';
import { addDaysIsoDate, formatSlotTime, todayIsoDate } from '../../utils/dateUtils';

export function StatusActions({ appointment }: { appointment: Appointment }) {
  const { user } = useAuth();
  const { showToast } = useToast();
  const queryClient = useQueryClient();
  const navigate = useNavigate();

  const [actionError, setActionError] = useState<string | null>(null);
  const [confirmTarget, setConfirmTarget] = useState<AppointmentStatus | null>(null);
  const [showReschedule, setShowReschedule] = useState(false);
  const [rescheduleDate, setRescheduleDate] = useState(todayIsoDate());
  const [selectedNewSlot, setSelectedNewSlot] = useState<Slot | null>(null);
  const [rescheduleReason, setRescheduleReason] = useState('');

  const statusMutation = useMutation({
    mutationFn: ({ status, note }: { status: AppointmentStatus; note?: string }) =>
      appointmentApi.changeStatus(appointment.id, { status, note }),
    onSuccess: (updated) => {
      setActionError(null);
      setConfirmTarget(null);
      showToast(`Appointment status updated to ${updated.status}.`, 'success');
      queryClient.invalidateQueries({ queryKey: ['appointment', appointment.id] });
      queryClient.invalidateQueries({ queryKey: ['appointment-history', appointment.id] });
      queryClient.invalidateQueries({ queryKey: ['appointments'] });
      queryClient.invalidateQueries({ queryKey: ['slots', appointment.doctorId] });
    },
    onError: (err) => {
      setActionError(extractApiErrorMessage(err, 'Failed to update status'));
      setConfirmTarget(null);
    },
  });

  const slotsQuery = useQuery({
    queryKey: ['reschedule-slots', appointment.doctorId, rescheduleDate],
    queryFn: () => schedulingApi.getSlots(appointment.doctorId, rescheduleDate),
    enabled: showReschedule && Boolean(rescheduleDate),
  });

  const rescheduleMutation = useMutation({
    mutationFn: () =>
      appointmentApi.reschedule(appointment.id, {
        newSlotStart: selectedNewSlot!.slotStart,
        reason: rescheduleReason || undefined,
      }),
    onSuccess: (newAppt) => {
      setShowReschedule(false);
      setActionError(null);
      showToast(`Rescheduled to appointment ${newAppt.appointmentNo}.`, 'success');
      queryClient.invalidateQueries({ queryKey: ['appointments'] });
      queryClient.invalidateQueries({ queryKey: ['slots', appointment.doctorId] });
      navigate(`/appointments/${newAppt.id}`);
    },
    onError: (err) => setActionError(extractApiErrorMessage(err, 'Failed to reschedule')),
  });

  if (!user) return null;

  const role = user.role;
  const st = appointment.status;
  const isStaff = role === 'RECEPTIONIST' || role === 'ADMIN';

  const canConfirm = st === 'BOOKED' && isStaff;
  const canCheckIn = st === 'CONFIRMED' && isStaff;
  const canComplete = st === 'CHECKED_IN' && (role === 'DOCTOR' || role === 'ADMIN');
  const canNoShow =
    st === 'CONFIRMED' && (role === 'RECEPTIONIST' || role === 'DOCTOR' || role === 'ADMIN');
  const canCancel = st === 'BOOKED' || st === 'CONFIRMED';
  const canReschedule =
    (st === 'BOOKED' || st === 'CONFIRMED') &&
    (role === 'PATIENT' || role === 'RECEPTIONIST' || role === 'ADMIN');

  return (
    <div>
      <ErrorAlert message={actionError} />

      <div className="d-flex flex-wrap gap-2">
        {canConfirm && (
          <Button
            variant="info"
            size="sm"
            disabled={statusMutation.isPending}
            onClick={() => statusMutation.mutate({ status: 'CONFIRMED' })}
            className="d-inline-flex align-items-center gap-1"
          >
            <CheckCircle2 size={14} aria-hidden="true" />
            <span>Confirm</span>
          </Button>
        )}
        {canCheckIn && (
          <Button
            variant="warning"
            size="sm"
            disabled={statusMutation.isPending}
            onClick={() => statusMutation.mutate({ status: 'CHECKED_IN' })}
            className="d-inline-flex align-items-center gap-1"
          >
            <UserCheck size={14} aria-hidden="true" />
            <span>Check In</span>
          </Button>
        )}
        {canComplete && (
          <Button
            variant="success"
            size="sm"
            disabled={statusMutation.isPending}
            onClick={() => statusMutation.mutate({ status: 'COMPLETED' })}
            className="d-inline-flex align-items-center gap-1"
          >
            <CheckCircle2 size={14} aria-hidden="true" />
            <span>Mark Completed</span>
          </Button>
        )}
        {canNoShow && (
          <Button
            variant="outline-danger"
            size="sm"
            disabled={statusMutation.isPending}
            onClick={() => setConfirmTarget('NO_SHOW')}
            className="d-inline-flex align-items-center gap-1"
          >
            <UserX size={14} aria-hidden="true" />
            <span>Mark No-Show</span>
          </Button>
        )}
        {canReschedule && (
          <Button
            variant="outline-primary"
            size="sm"
            disabled={statusMutation.isPending}
            onClick={() => {
              setActionError(null);
              setSelectedNewSlot(null);
              setShowReschedule(true);
            }}
            className="d-inline-flex align-items-center gap-1"
          >
            <CalendarClock size={14} aria-hidden="true" />
            <span>Reschedule</span>
          </Button>
        )}
        {canCancel && (
          <Button
            variant="danger"
            size="sm"
            disabled={statusMutation.isPending}
            onClick={() => setConfirmTarget('CANCELLED')}
            className="d-inline-flex align-items-center gap-1"
          >
            <XCircle size={14} aria-hidden="true" />
            <span>Cancel Appointment</span>
          </Button>
        )}
      </div>

      <ConfirmModal
        show={Boolean(confirmTarget)}
        title={confirmTarget === 'CANCELLED' ? 'Cancel Appointment' : 'Mark as No-Show'}
        message={
          confirmTarget === 'CANCELLED'
            ? 'Are you sure you want to cancel this appointment? The slot will be freed immediately.'
            : 'Confirm marking this appointment as NO_SHOW (allowed only after slot end time).'
        }
        confirmLabel={confirmTarget === 'CANCELLED' ? 'Yes, Cancel' : 'Mark No-Show'}
        showNoteInput
        isSubmitting={statusMutation.isPending}
        onConfirm={(note) => {
          if (confirmTarget) {
            statusMutation.mutate({ status: confirmTarget, note: note || undefined });
          }
        }}
        onCancel={() => setConfirmTarget(null)}
      />

      <Modal show={showReschedule} onHide={() => setShowReschedule(false)} size="lg" centered>
        <Modal.Header closeButton>
          <Modal.Title className="fs-5 fw-semibold">
            Reschedule Appointment #{appointment.appointmentNo}
          </Modal.Title>
        </Modal.Header>
        <Modal.Body>
          <ErrorAlert message={actionError} />
          <Row className="g-3 mb-3">
            <Col md={5}>
              <Form.Group controlId="rescheduleDateInput">
                <Form.Label className="small fw-semibold">New Date</Form.Label>
                <Form.Control
                  type="date"
                  min={todayIsoDate()}
                  max={addDaysIsoDate(30)}
                  value={rescheduleDate}
                  onChange={(e) => {
                    setRescheduleDate(e.target.value);
                    setSelectedNewSlot(null);
                  }}
                />
              </Form.Group>
            </Col>
            <Col md={7}>
              <Form.Group controlId="rescheduleReasonInput">
                <Form.Label className="small fw-semibold">Reason (optional)</Form.Label>
                <Form.Control
                  type="text"
                  placeholder="Reason for reschedule"
                  value={rescheduleReason}
                  onChange={(e) => setRescheduleReason(e.target.value)}
                />
              </Form.Group>
            </Col>
          </Row>

          {slotsQuery.isLoading ? (
            <Loader variant="table" rows={3} label="Loading free slots..." />
          ) : slotsQuery.data && slotsQuery.data.length === 0 ? (
            <Alert variant="secondary" className="mb-0">
              No free slots available on {rescheduleDate}.
            </Alert>
          ) : (
            <Row className="g-2">
              {slotsQuery.data?.map((slot) => {
                const isSelected = selectedNewSlot?.slotStart === slot.slotStart;
                const isAvailable = slot.available;
                return (
                  <Col xs={6} sm={4} md={3} key={slot.slotStart}>
                    <Button
                      variant={
                        !isAvailable
                          ? 'outline-secondary'
                          : isSelected
                          ? 'primary'
                          : 'outline-primary'
                      }
                      size="sm"
                      disabled={!isAvailable}
                      className={`w-100 ${!isAvailable ? 'md-slot-btn-unavailable' : ''}`}
                      onClick={() => isAvailable && setSelectedNewSlot(slot)}
                    >
                      {formatSlotTime(slot.slotStart)}
                    </Button>
                  </Col>
                );
              })}
            </Row>
          )}
        </Modal.Body>
        <Modal.Footer>
          <Button variant="outline-secondary" onClick={() => setShowReschedule(false)}>
            Close
          </Button>
          <Button
            variant="primary"
            disabled={!selectedNewSlot || rescheduleMutation.isPending}
            onClick={() => rescheduleMutation.mutate()}
            className="d-inline-flex align-items-center gap-2"
          >
            {rescheduleMutation.isPending && <Spinner animation="border" size="sm" aria-hidden="true" />}
            <span>
              {rescheduleMutation.isPending ? 'Rescheduling...' : 'Confirm Reschedule'}
            </span>
          </Button>
        </Modal.Footer>
      </Modal>
    </div>
  );
}
