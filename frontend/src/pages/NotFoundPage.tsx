import { FileQuestion } from 'lucide-react';
import { Card } from 'react-bootstrap';
import { Link } from 'react-router-dom';

export function NotFoundPage() {
  return (
    <div className="md-auth-wrapper">
      <Card className="md-auth-card text-center">
        <Card.Body className="p-4 p-sm-5">
          <div className="md-empty-icon mx-auto mb-3" aria-hidden="true">
            <FileQuestion size={24} />
          </div>
          <h1 className="h3 fw-bold mb-2">404 — Page Not Found</h1>
          <p className="text-muted small mb-4">
            The requested MediDesk route does not exist or may have moved.
          </p>
          <Link to="/dashboard" className="btn btn-primary">
            Back to Dashboard
          </Link>
        </Card.Body>
      </Card>
    </div>
  );
}
