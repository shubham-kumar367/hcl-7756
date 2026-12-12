import { useState } from 'react';
import { Button, Form, Modal, Spinner } from 'react-bootstrap';

interface ConfirmModalProps {
  show: boolean;
  title: string;
  message: string;
  confirmLabel?: string;
  confirmVariant?: string;
  showNoteInput?: boolean;
  isSubmitting?: boolean;
  onConfirm: (note: string) => void;
  onCancel: () => void;
}

export function ConfirmModal({
  show,
  title,
  message,
  confirmLabel = 'Confirm',
  confirmVariant = 'danger',
  showNoteInput = false,
  isSubmitting = false,
  onConfirm,
  onCancel,
}: ConfirmModalProps) {
  const [note, setNote] = useState('');

  const handleConfirm = () => {
    onConfirm(note);
    setNote('');
  };

  return (
    <Modal show={show} onHide={onCancel} centered>
      <Modal.Header closeButton>
        <Modal.Title className="fs-5 fw-semibold">{title}</Modal.Title>
      </Modal.Header>
      <Modal.Body>
        <p className="mb-3">{message}</p>
        {showNoteInput && (
          <Form.Group controlId="confirmModalNote">
            <Form.Label className="small fw-medium">Note / Reason (optional)</Form.Label>
            <Form.Control
              type="text"
              placeholder="Enter note..."
              value={note}
              onChange={(e) => setNote(e.target.value)}
            />
          </Form.Group>
        )}
      </Modal.Body>
      <Modal.Footer>
        <Button variant="outline-secondary" onClick={onCancel} disabled={isSubmitting}>
          Cancel
        </Button>
        <Button
          variant={confirmVariant}
          onClick={handleConfirm}
          disabled={isSubmitting}
          className="d-inline-flex align-items-center gap-2"
        >
          {isSubmitting && <Spinner animation="border" size="sm" aria-hidden="true" />}
          <span>{isSubmitting ? 'Processing...' : confirmLabel}</span>
        </Button>
      </Modal.Footer>
    </Modal>
  );
}
