import { ReactNode, useState } from 'react';
import {
  CalendarCheck,
  CalendarClock,
  LayoutDashboard,
  MessageSquareWarning,
  Receipt,
  ShieldCheck,
  Stethoscope,
  UserCog,
  Users,
} from 'lucide-react';
import { Offcanvas } from 'react-bootstrap';
import { NavLink } from 'react-router-dom';
import { useAuth } from '../auth/useAuth';
import { AppNavbar } from './AppNavbar';

interface NavItem {
  to: string;
  label: string;
  icon: ReactNode;
}

export function AppLayout({ children }: { children: ReactNode }) {
  const { isAuthenticated, user } = useAuth();
  const [sidebarCollapsed, setSidebarCollapsed] = useState(false);
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  const navItems: NavItem[] = isAuthenticated
    ? [
        { to: '/dashboard', label: 'Dashboard', icon: <LayoutDashboard size={18} aria-hidden="true" /> },
        { to: '/doctors', label: 'Doctors & Slots', icon: <Stethoscope size={18} aria-hidden="true" /> },
        { to: '/appointments', label: 'Appointments', icon: <CalendarCheck size={18} aria-hidden="true" /> },
        { to: '/invoices', label: 'Invoices', icon: <Receipt size={18} aria-hidden="true" /> },
        ...(user?.role === 'DOCTOR'
          ? [
              {
                to: '/doctor/schedule',
                label: 'My Schedule',
                icon: <CalendarClock size={18} aria-hidden="true" />,
              },
            ]
          : []),
        ...(user?.role === 'ADMIN'
          ? [
              {
                to: '/admin/doctors',
                label: 'Manage Doctors',
                icon: <UserCog size={18} aria-hidden="true" />,
              },
              {
                to: '/admin/receptionists',
                label: 'Manage Receptionists',
                icon: <Users size={18} aria-hidden="true" />,
              },
              {
                to: '/admin/users',
                label: 'Manage Users',
                icon: <ShieldCheck size={18} aria-hidden="true" />,
              },
              {
                to: '/admin/feedback',
                label: 'Feedback Moderation',
                icon: <MessageSquareWarning size={18} aria-hidden="true" />,
              },
            ]
          : []),
      ]
    : [];

  return (
    <div className="md-shell">
      <AppNavbar
        sidebarCollapsed={sidebarCollapsed}
        onToggleSidebar={() => setSidebarCollapsed((c) => !c)}
        onOpenMobileMenu={() => setMobileMenuOpen(true)}
      />

      <div className="md-shell-body">
        {isAuthenticated && navItems.length > 0 && (
          <aside
            className={`md-sidebar d-none d-lg-block ${
              sidebarCollapsed ? 'md-sidebar-collapsed' : ''
            }`}
            aria-label="Primary navigation"
          >
            <nav className="md-sidebar-inner">
              {!sidebarCollapsed && <div className="md-sidebar-label">Clinic Navigation</div>}
              {navItems.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  title={sidebarCollapsed ? item.label : undefined}
                  aria-label={sidebarCollapsed ? item.label : undefined}
                  className={({ isActive }) => `md-nav-link ${isActive ? 'active' : ''}`}
                >
                  {item.icon}
                  {!sidebarCollapsed && <span>{item.label}</span>}
                </NavLink>
              ))}
            </nav>
          </aside>
        )}

        <main className="md-main">{children}</main>
      </div>

      <Offcanvas
        show={mobileMenuOpen}
        onHide={() => setMobileMenuOpen(false)}
        placement="start"
        aria-label="Mobile navigation drawer"
      >
        <Offcanvas.Header closeButton>
          <Offcanvas.Title className="fw-bold d-flex align-items-center gap-2">
            <Stethoscope size={20} className="text-primary" aria-hidden="true" />
            <span>MediDesk</span>
          </Offcanvas.Title>
        </Offcanvas.Header>
        <Offcanvas.Body className="d-flex flex-column gap-1">
          {navItems.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              onClick={() => setMobileMenuOpen(false)}
              className={({ isActive }) => `md-nav-link ${isActive ? 'active' : ''}`}
            >
              {item.icon}
              <span>{item.label}</span>
            </NavLink>
          ))}
        </Offcanvas.Body>
      </Offcanvas>
    </div>
  );
}
