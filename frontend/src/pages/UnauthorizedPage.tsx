import { Container } from 'react-bootstrap';
import { Link } from 'react-router-dom';

export function UnauthorizedPage() {
  return (
    <Container className="py-5 text-center">
      <h1 className="display-5 fw-bold text-danger">403 — Unauthorized</h1>
      <p className="text-muted mb-4">
        Your current role does not have permission to view this page.
      </p>
      <Link to="/dashboard" className="btn btn-primary">
        Back to Dashboard
      </Link>
    </Container>
  );
}
