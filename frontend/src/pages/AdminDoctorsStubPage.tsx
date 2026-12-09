import { Alert, Container } from 'react-bootstrap';

export function AdminDoctorsStubPage() {
  return (
    <Container className="py-4">
      <h2 className="fw-bold mb-3">Doctor Management (Admin Only)</h2>
      <Alert variant="info">
        This route is protected by <code>allowedRoles=[&apos;ADMIN&apos;]</code>. Full doctor
        creation and management UI will be added in Phase 2.
      </Alert>
    </Container>
  );
}
