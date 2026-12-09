import { Container } from 'react-bootstrap';
import { Link } from 'react-router-dom';

export function NotFoundPage() {
  return (
    <Container className="py-5 text-center">
      <h1 className="display-5 fw-bold">404 — Page Not Found</h1>
      <p className="text-muted mb-4">The requested page does not exist.</p>
      <Link to="/dashboard" className="btn btn-primary">
        Go Home
      </Link>
    </Container>
  );
}
