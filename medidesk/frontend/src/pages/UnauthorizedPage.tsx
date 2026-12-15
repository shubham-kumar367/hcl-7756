import { ShieldAlert } from 'lucide-react';
import { Card } from 'react-bootstrap';
import { Link } from 'react-router-dom';

export function UnauthorizedPage() {
  return (
    <div className="md-auth-wrapper">
      <Card className="md-auth-card text-center">
        <Card.Body className="p-4 p-sm-5">
          <div className="md-empty-icon mx-auto mb-3 text-danger" aria-hidden="true">
            <ShieldAlert size={24} />
          </div>
          <h1 className="h3 fw-bold mb-2 text-danger">403 — Access Restricted</h1>
          <p className="text-muted small mb-4">
            Your current role does not have permission to view this page.
          </p>
          <Link to="/dashboard" className="btn btn-primary">
            Back to Dashboard
          </Link>
        </Card.Body>
      </Card>
    </div>
  );
}
