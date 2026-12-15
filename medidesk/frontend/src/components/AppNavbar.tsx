import {
  LogOut,
  Menu,
  Monitor,
  Moon,
  PanelLeftClose,
  PanelLeftOpen,
  Stethoscope,
  Sun,
} from 'lucide-react';
import { Button, Container, Nav, Navbar } from 'react-bootstrap';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/useAuth';
import { useTheme } from '../theme/ThemeContext';

const MODE_LABELS = {
  light: 'Light',
  dark: 'Dark',
  system: 'System',
} as const;

interface AppNavbarProps {
  sidebarCollapsed?: boolean;
  onToggleSidebar?: () => void;
  onOpenMobileMenu?: () => void;
}

export function AppNavbar({
  sidebarCollapsed = false,
  onToggleSidebar,
  onOpenMobileMenu,
}: AppNavbarProps) {
  const { isAuthenticated, user, logout } = useAuth();
  const { mode, resolvedTheme, cycleMode } = useTheme();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  const ThemeIcon = mode === 'light' ? Sun : mode === 'dark' ? Moon : Monitor;
  const nextModeLabel =
    mode === 'system' ? 'Light' : mode === 'light' ? 'Dark' : 'System';

  return (
    <Navbar className="md-navbar sticky-top">
      <Container fluid className="px-3 px-lg-4">
        <div className="d-flex align-items-center gap-2">
          {isAuthenticated && onOpenMobileMenu && (
            <button
              type="button"
              className="md-icon-btn d-lg-none"
              onClick={onOpenMobileMenu}
              aria-label="Open navigation menu"
            >
              <Menu size={18} aria-hidden="true" />
            </button>
          )}
          {isAuthenticated && onToggleSidebar && (
            <button
              type="button"
              className="md-icon-btn d-none d-lg-inline-flex"
              onClick={onToggleSidebar}
              aria-label={sidebarCollapsed ? 'Expand sidebar' : 'Collapse sidebar'}
              title={sidebarCollapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            >
              {sidebarCollapsed ? (
                <PanelLeftOpen size={17} aria-hidden="true" />
              ) : (
                <PanelLeftClose size={17} aria-hidden="true" />
              )}
            </button>
          )}
          <Navbar.Brand as={Link} to="/" className="fw-bold d-flex align-items-center gap-2 mb-0">
            <Stethoscope size={20} aria-hidden="true" />
            <span>MediDesk</span>
          </Navbar.Brand>
        </div>

        <Nav className="align-items-center gap-2 ms-auto flex-row">
          <button
            type="button"
            className="md-theme-toggle"
            onClick={cycleMode}
            aria-label={`Theme mode: ${MODE_LABELS[mode]} (active: ${resolvedTheme}). Switch to ${nextModeLabel}.`}
            title={`Theme: ${MODE_LABELS[mode]} (${resolvedTheme})`}
          >
            <ThemeIcon size={15} aria-hidden="true" />
            <span className="d-none d-sm-inline">{MODE_LABELS[mode]}</span>
          </button>

          {isAuthenticated && user ? (
            <div className="d-flex align-items-center gap-2">
              <div className="d-none d-md-flex align-items-center gap-2 small">
                <span className="fw-medium">{user.fullName}</span>
                <span className="md-role-badge">{user.role}</span>
              </div>
              <Button
                variant="outline-secondary"
                size="sm"
                onClick={handleLogout}
                className="d-inline-flex align-items-center gap-1"
                aria-label="Logout"
              >
                <LogOut size={14} aria-hidden="true" />
                <span className="d-none d-sm-inline">Logout</span>
              </Button>
            </div>
          ) : (
            <div className="d-flex align-items-center gap-1">
              <Nav.Link as={NavLink} to="/login" className="px-2 py-1">
                Login
              </Nav.Link>
              <Nav.Link as={NavLink} to="/register" className="px-2 py-1">
                Register
              </Nav.Link>
            </div>
          )}
        </Nav>
      </Container>
    </Navbar>
  );
}
