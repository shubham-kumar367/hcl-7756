import { AlertCircle, RefreshCw } from 'lucide-react';
import { Alert, Button } from 'react-bootstrap';

interface ErrorAlertProps {
  message: string | null;
  onRetry?: () => void;
}

export function ErrorAlert({ message, onRetry }: ErrorAlertProps) {
  if (!message) return null;
  return (
    <Alert
      variant="danger"
      role="alert"
      className="mb-3 d-flex align-items-center justify-content-between gap-3 flex-wrap"
    >
      <div className="d-flex align-items-center gap-2">
        <AlertCircle size={18} className="flex-shrink-0" aria-hidden="true" />
        <span>{message}</span>
      </div>
      {onRetry && (
        <Button
          variant="outline-danger"
          size="sm"
          onClick={onRetry}
          className="d-inline-flex align-items-center gap-1"
        >
          <RefreshCw size={14} aria-hidden="true" />
          <span>Retry</span>
        </Button>
      )}
    </Alert>
  );
}
