import { Card, Col, Row, Spinner } from 'react-bootstrap';

interface LoaderProps {
  label?: string;
  variant?: 'spinner' | 'cards' | 'table';
  rows?: number;
}

export function Loader({ label = 'Loading...', variant = 'spinner', rows = 4 }: LoaderProps) {
  if (variant === 'cards') {
    return (
      <Row className="g-3" aria-label={label} role="status">
        {Array.from({ length: rows }).map((_, idx) => (
          <Col md={6} lg={4} key={idx}>
            <Card className="p-3 h-100">
              <div className="md-skeleton md-skel-title mb-2" />
              <div className="md-skeleton md-skel-sub mb-3" />
              <div className="md-skeleton md-skel-btn" />
            </Card>
          </Col>
        ))}
      </Row>
    );
  }

  if (variant === 'table') {
    return (
      <div className="p-3 d-flex flex-column gap-2" aria-label={label} role="status">
        {Array.from({ length: rows }).map((_, idx) => (
          <div key={idx} className="md-skeleton md-skel-row" />
        ))}
      </div>
    );
  }

  return (
    <div className="d-flex flex-column align-items-center justify-content-center py-5" role="status">
      <Spinner animation="border" variant="primary" />
      <span className="mt-2 text-muted small">{label}</span>
    </div>
  );
}
