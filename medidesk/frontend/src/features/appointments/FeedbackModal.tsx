import { useEffect, useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { zodResolver } from '@hookform/resolvers/zod';
import { Controller, useForm } from 'react-hook-form';
import { Button, Form, Modal, Spinner } from 'react-bootstrap';
import { z } from 'zod';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { feedbackApi } from '../../api/feedbackApi';
import { ErrorAlert } from '../../components/ErrorAlert';
import { StarRatingInput } from '../../components/StarRatingInput';
import { useToast } from '../../components/ToastContext';
import { Feedback } from '../../types';

const feedbackSchema = z.object({
  rating: z.number().int().min(1, 'Please select a star rating (1 to 5)').max(5),
  comment: z
    .string()
    .max(500, 'Comment must not exceed 500 characters')
    .optional(),
});

type FeedbackFormValues = z.infer<typeof feedbackSchema>;

interface FeedbackModalProps {
  show: boolean;
  appointmentId: number;
  appointmentNo: string;
  initialFeedback?: Feedback | null;
  onClose: () => void;
  onSaved?: (saved: Feedback) => void;
}

export function FeedbackModal({
  show,
  appointmentId,
  appointmentNo,
  initialFeedback,
  onClose,
  onSaved,
}: FeedbackModalProps) {
  const isEdit = Boolean(initialFeedback);
  const queryClient = useQueryClient();
  const { showToast } = useToast();
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    control,
    register,
    handleSubmit,
    watch,
    reset,
    formState: { errors },
  } = useForm<FeedbackFormValues>({
    resolver: zodResolver(feedbackSchema),
    defaultValues: {
      rating: initialFeedback?.rating ?? 0,
      comment: initialFeedback?.comment ?? '',
    },
  });

  useEffect(() => {
    if (show) {
      setServerError(null);
      reset({
        rating: initialFeedback?.rating ?? 0,
        comment: initialFeedback?.comment ?? '',
      });
    }
  }, [show, initialFeedback, reset]);

  const commentText = watch('comment') ?? '';

  const mutation = useMutation({
    mutationFn: (values: FeedbackFormValues) => {
      const payload = {
        rating: values.rating,
        comment: values.comment?.trim() ? values.comment.trim() : undefined,
      };
      return isEdit
        ? feedbackApi.updateFeedback(appointmentId, payload)
        : feedbackApi.submitFeedback(appointmentId, payload);
    },
    onSuccess: (saved) => {
      queryClient.invalidateQueries({ queryKey: ['appointments'] });
      queryClient.invalidateQueries({ queryKey: ['appointment', appointmentId] });
      queryClient.invalidateQueries({ queryKey: ['appointment-feedback', appointmentId] });
      queryClient.invalidateQueries({ queryKey: ['doctor-rating'] });
      queryClient.invalidateQueries({ queryKey: ['doctor-ratings-bulk'] });
      queryClient.invalidateQueries({ queryKey: ['doctor-feedback'] });
      showToast('Thanks for your feedback', 'success');
      onSaved?.(saved);
      onClose();
    },
    onError: (err) => {
      setServerError(extractApiErrorMessage(err, 'Failed to save feedback'));
    },
  });

  return (
    <Modal show={show} onHide={() => !mutation.isPending && onClose()} centered>
      <Modal.Header closeButton>
        <Modal.Title className="h5 fw-bold">
          {isEdit ? `Edit Feedback (${appointmentNo})` : `Rate Your Visit (${appointmentNo})`}
        </Modal.Title>
      </Modal.Header>
      <Form onSubmit={handleSubmit((vals) => mutation.mutate(vals))} noValidate>
        <Modal.Body className="p-4">
          <ErrorAlert message={serverError} />

          <Form.Group className="mb-3">
            <Form.Label className="small fw-semibold d-block">Overall Rating *</Form.Label>
            <Controller
              name="rating"
              control={control}
              render={({ field }) => (
                <StarRatingInput
                  value={field.value}
                  onChange={field.onChange}
                  disabled={mutation.isPending}
                  label="Doctor consultation rating"
                />
              )}
            />
            {errors.rating && (
              <div className="text-danger small mt-1">{errors.rating.message}</div>
            )}
          </Form.Group>

          <Form.Group controlId="feedbackCommentInput">
            <div className="d-flex justify-content-between align-items-center mb-1">
              <Form.Label className="small fw-semibold mb-0">
                Comments (optional)
              </Form.Label>
              <span className="small text-muted">{commentText.length} / 500</span>
            </div>
            <Form.Control
              as="textarea"
              rows={4}
              maxLength={500}
              isInvalid={Boolean(errors.comment)}
              placeholder="Share how your consultation went..."
              {...register('comment')}
            />
            <Form.Text className="text-muted">
              Do not include phone numbers or personal details.
            </Form.Text>
            <Form.Control.Feedback type="invalid">
              {errors.comment?.message}
            </Form.Control.Feedback>
          </Form.Group>
        </Modal.Body>
        <Modal.Footer>
          <Button variant="outline-secondary" onClick={onClose} disabled={mutation.isPending}>
            Cancel
          </Button>
          <Button
            type="submit"
            variant="primary"
            disabled={mutation.isPending}
            className="d-inline-flex align-items-center gap-2"
          >
            {mutation.isPending && <Spinner animation="border" size="sm" aria-hidden="true" />}
            <span>
              {mutation.isPending
                ? 'Saving...'
                : isEdit
                  ? 'Save Changes'
                  : 'Submit Feedback'}
            </span>
          </Button>
        </Modal.Footer>
      </Form>
    </Modal>
  );
}
