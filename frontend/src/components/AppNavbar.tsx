import { Monitor, Moon, Sun } from 'lucide-react';
import { Badge, Button, Container, Nav, Navbar } from 'react-bootstrap';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/useAuth';
import { useTheme } from '../theme/ThemeContext';

const MODE_LABELS = {
  light: 'Light',
  dark: 'Dark',
  system: 'System',
} as const;

export function AppNavbar() {
  const { isAuthenticated, user, logout } = useAuth();
  const { mode, resolvedTheme, cycleMode } = useTheme();
  const navigate = useNavigate();
  const location = useLocation();

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  const ThemeIcon = mode === 'light' ? Sun : mode === 'dark' ? Moon : Monitor;
  const nextModeLabel =
    mode === 'system' ? 'Light' : mode === 'light' ? 'Dark' : 'System';

  return (
    <Navbar expand="lg" className="md-navbar sticky-top">
      <Container>
        <Navbar.Brand as={Link} to="/" className="fw-bold d-flex align-items-center gap-2">
          <span>MediDesk</span>
        </Navbar.Brand>
        <div className="d-flex align-items-center gap-2 d-lg-none">
          <button
            type="button"
            className="md-theme-toggle"
            onClick={cycleMode}
            aria-label={`Theme mode: ${MODE_LABELS[mode]} (active: ${resolvedTheme}). Switch to ${nextModeLabel}.`}
            title={`Theme: ${MODE_LABELS[mode]} (${resolvedTheme})`}
          >
            <ThemeIcon size={15} aria-hidden="true" />
            <span>{MODE_LABELS[mode]}</span>
          </button>
          <Navbar.Toggle aria-controls="medidesk-nav" />
        </div>
        <Navbar.Collapse id="medidesk-nav">
          <Nav className="me-auto">
            {isAuthenticated && (
              <>
                <Nav.Link
                  as={Link}
                  to="/dashboard"
                  active={location.pathname === '/dashboard'}
                >
                  Dashboard
                </Nav.Link>
                <Nav.Link
                  as={Link}
                  to="/doctors"
                  active={location.pathname.startsWith('/doctors')}
                >
                  Doctors &amp; Slots
                </Nav.Link>
                <Nav.Link
                  as={Link}
                  to="/appointments"
                  active={location.pathname.startsWith('/appointments')}
                >
                  Appointments
                </Nav.Link>
                <Nav.Link
                  as={Link}
                  to="/invoices"
                  active={location.pathname.startsWith('/invoices')}
                >
                  Invoices
                </Nav.Link>
              </>
            )}
            {user?.role === 'DOCTOR' && (
              <Nav.Link
                as={Link}
                to="/doctor/schedule"
                active={location.pathname === '/doctor/schedule'}
              >
                My Schedule
              </Nav.Link>
            )}
            {user?.role === 'ADMIN' && (
              <Nav.Link
                as={Link}
                to="/admin/doctors"
                active={location.pathname === '/admin/doctors'}
              >
                Manage Doctors
              </Nav.Link>
            )}
          </Nav>
          <Nav className="align-items-center gap-2">
            <button
              type="button"
              className="md-theme-toggle d-none d-lg-inline-flex"
              onClick={cycleMode}
              aria-label={`Theme mode: ${MODE_LABELS[mode]} (active: ${resolvedTheme}). Switch to ${nextModeLabel}.`}
              title={`Theme: ${MODE_LABELS[mode]} (${resolvedTheme})`}
            >
              <ThemeIcon size={15} aria-hidden="true" />
              <span>{MODE_LABELS[mode]}</span>
            </button>
            {isAuthenticated && user ? (
              <>
                <span className="small text-body-secondary">
                  {user.fullName}{' '}
                  <Badge bg="primary">{user.role}</Badge>
                </span>
                <Button variant="outline-secondary" size="sm" onClick={handleLogout}>
                  Logout
                </Button>
              </>
            ) : (
              <>
                <Nav.Link as={Link} to="/login" active={location.pathname === '/login'}>
                  Login
                </Nav.Link>
                <Nav.Link as={Link} to="/register" active={location.pathname === '/register'}>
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
