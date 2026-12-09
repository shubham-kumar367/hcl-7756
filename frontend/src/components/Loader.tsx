import { Spinner } from 'react-bootstrap';

export function Loader({ label = 'Loading...' }: { label?: string }) {
  return (
    <div className="d-flex flex-column align-items-center justify-content-center py-5">
      <Spinner animation="border" variant="primary" role="status" />
      <span className="mt-2 text-muted small">{label}</span>
    </div>
  );
}
