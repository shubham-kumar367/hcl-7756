import { useState } from 'react';
import { Button, Form, Modal } from 'react-bootstrap';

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
        <Modal.Title>{title}</Modal.Title>
      </Modal.Header>
      <Modal.Body>
        <p className="mb-3">{message}</p>
        {showNoteInput && (
          <Form.Group>
            <Form.Label className="small">Note / Reason (optional)</Form.Label>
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
        <Button variant="secondary" onClick={onCancel} disabled={isSubmitting}>
          Close
        </Button>
        <Button variant={confirmVariant} onClick={handleConfirm} disabled={isSubmitting}>
          {isSubmitting ? 'Processing...' : confirmLabel}
        </Button>
      </Modal.Footer>
    </Modal>
  );
}
