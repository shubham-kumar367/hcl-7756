import { Alert } from 'react-bootstrap';

export function ErrorAlert({ message }: { message: string | null }) {
  if (!message) return null;
  return (
    <Alert variant="danger" className="mb-3">
      {message}
    </Alert>
  );
}
