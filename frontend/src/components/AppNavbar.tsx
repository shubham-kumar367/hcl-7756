import { Badge, Button, Container, Nav, Navbar } from 'react-bootstrap';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/useAuth';

export function AppNavbar() {
  const { isAuthenticated, user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  return (
    <Navbar bg="dark" variant="dark" expand="lg" className="shadow-sm">
      <Container>
        <Navbar.Brand as={Link} to="/" className="fw-bold">
          MediDesk
        </Navbar.Brand>
        <Navbar.Toggle aria-controls="medidesk-nav" />
        <Navbar.Collapse id="medidesk-nav">
          <Nav className="me-auto">
            {isAuthenticated && (
              <>
                <Nav.Link as={Link} to="/dashboard">
                  Dashboard
                </Nav.Link>
                <Nav.Link as={Link} to="/doctors">
                  Doctors &amp; Slots
                </Nav.Link>
                <Nav.Link as={Link} to="/appointments">
                  Appointments
                </Nav.Link>
                <Nav.Link as={Link} to="/invoices">
                  Invoices
                </Nav.Link>
              </>
            )}
            {user?.role === 'DOCTOR' && (
              <Nav.Link as={Link} to="/doctor/schedule">
                My Schedule
              </Nav.Link>
            )}
            {user?.role === 'ADMIN' && (
              <Nav.Link as={Link} to="/admin/doctors">
                Manage Doctors
              </Nav.Link>
            )}
          </Nav>
          <Nav className="align-items-center gap-2">
            {isAuthenticated && user ? (
              <>
                <span className="text-light small">
                  {user.fullName}{' '}
                  <Badge bg="info" text="dark">
                    {user.role}
                  </Badge>
                </span>
                <Button variant="outline-light" size="sm" onClick={handleLogout}>
                  Logout
                </Button>
              </>
            ) : (
              <>
                <Nav.Link as={Link} to="/login">
                  Login
                </Nav.Link>
                <Nav.Link as={Link} to="/register">
                  Register
                </Nav.Link>
              </>
            )}
          </Nav>
        </Navbar.Collapse>
      </Container>
    </Navbar>
  );
}
