import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { attendanceApi, employeesApi, payrollApi } from '../api/services.js';
import { errMsg } from '../api/client.js';
import { useAuth } from '../context/AuthContext.jsx';
import { Notice, PageHeader } from '../components/ui.jsx';
import { attOut, empName, today } from '../utils.js';

function Stat({ value, text }) {
  return (
    <div className="stat">
      <div className="stat-value">{value}</div>
      <div className="muted">{text}</div>
    </div>
  );
}

export default function Dashboard() {
  const { user, isAdmin } = useAuth();
  const [stats, setStats] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    (async () => {
      try {
        const t = today();
        if (isAdmin) {
          const [emps, att] = await Promise.all([employeesApi.getAll(), attendanceApi.list({ date: t })]);
          setStats({
            employees: emps.length,
            checkedIn: att.length,
            stillWorking: att.filter((a) => !attOut(a)).length,
          });
        } else {
          const [att, hist] = await Promise.all([
            attendanceApi.list({ employeeId: user.id, date: t }),
            payrollApi.history(user.id).catch(() => []),
          ]);
          setStats({
            status: att[0] ? (attOut(att[0]) ? 'Checked out' : 'Checked in') : 'Not checked in',
            payslips: hist.length,
          });
        }
      } catch (e) {
        setError(errMsg(e));
      }
    })();
  }, [isAdmin, user.id]);

  return (
    <>
      <PageHeader title={`Hello, ${empName(user).split(' ')[0]}`} subtitle={new Date().toDateString()} />
      <Notice>{error}</Notice>

      {stats && isAdmin && (
        <div className="stats">
          <Stat value={stats.employees} text="Employees" />
          <Stat value={stats.checkedIn} text="Checked in today" />
          <Stat value={stats.stillWorking} text="Not yet checked out" />
        </div>
      )}
      {stats && !isAdmin && (
        <div className="stats">
          <Stat value={stats.status} text="Today's attendance" />
          <Stat value={stats.payslips} text="Payroll records" />
        </div>
      )}

      <section className="panel">
        <h2>Shortcuts</h2>
        <div className="links">
          <Link className="btn" to="/attendance">Check in or out</Link>
          {isAdmin && <Link className="btn secondary" to="/employees">Manage employees</Link>}
          {isAdmin && <Link className="btn secondary" to="/payroll/calculate">Run payroll</Link>}
          <Link className="btn secondary" to="/payroll/history">Payroll history</Link>
        </div>
      </section>
    </>
  );
}
