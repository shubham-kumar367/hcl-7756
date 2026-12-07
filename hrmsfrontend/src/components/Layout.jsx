import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext.jsx';
import { empName } from '../utils.js';

const LINKS = [
  { to: '/dashboard', text: 'Dashboard' },
  { to: '/employees', text: 'Employees', admin: true },
  { to: '/attendance', text: 'Attendance' },
  { to: '/payroll/structure', text: 'Salary structure', admin: true },
  { to: '/payroll/calculate', text: 'Run payroll', admin: true },
  { to: '/payroll/history', text: 'Payroll history' },
  { to: '/profile', text: 'My profile' },
];

export default function Layout() {
  const { user, isAdmin, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="shell">
      <aside className="sidebar">
        <div className="brand">HRMS</div>
        <nav>
          {LINKS.filter((l) => !l.admin || isAdmin).map((l) => (
            <NavLink key={l.to} to={l.to} className={({ isActive }) => (isActive ? 'active' : '')}>
              {l.text}
            </NavLink>
          ))}
        </nav>
        <div className="me">
          <div className="me-name">{empName(user)}</div>
          <div className="me-sub">{user.email}</div>
          <button className="btn ghost" onClick={handleLogout}>Log out</button>
        </div>
      </aside>
      <main className="content">
        <Outlet />
      </main>
    </div>
  );
}
