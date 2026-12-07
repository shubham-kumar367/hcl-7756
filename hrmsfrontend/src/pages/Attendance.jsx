import { useEffect, useState } from 'react';
import { attendanceApi } from '../api/services.js';
import { errMsg } from '../api/client.js';
import { useAuth } from '../context/AuthContext.jsx';
import { DataTable, Field, Notice, PageHeader } from '../components/ui.jsx';
import { attEmp, attIn, attOut, fmtDate, fmtTime, today } from '../utils.js';

export default function Attendance() {
  const { user, isAdmin } = useAuth();
  const [rows, setRows] = useState([]);
  const [mine, setMine] = useState(null);
  const [filters, setFilters] = useState({ employeeId: '', date: '' });
  const [error, setError] = useState('');
  const [ok, setOk] = useState('');

  const loadMine = async () => {
    const r = await attendanceApi.list({ employeeId: user.id, date: today() });
    setMine(r[0] ?? null);
  };

  const loadRows = async (f = filters) => {
    const params = {};
    if (!isAdmin) params.employeeId = user.id;
    else if (f.employeeId) params.employeeId = f.employeeId;
    if (f.date) params.date = f.date;
    setRows(await attendanceApi.list(params));
  };

  const refresh = async (f) => {
    try {
      await Promise.all([loadRows(f), loadMine()]);
    } catch (e) {
      setError(errMsg(e));
    }
  };
  useEffect(() => { refresh(); }, []); // eslint-disable-line react-hooks/exhaustive-deps

  const act = async (fn, success, conflict, notFound) => {
    setError(''); setOk('');
    try {
      await fn();
      setOk(success);
      refresh();
    } catch (e) {
      setError(e.response?.status === 409 && conflict ? conflict : e.response?.status === 404 && notFound ? notFound : errMsg(e));
    }
  };

  const checkIn = () => act(() => attendanceApi.checkIn(user.id), 'Checked in.', 'You have already checked in today.');
  const checkOut = () => act(() => attendanceApi.checkOut(mine.id), 'Checked out.', null, 'This record is already checked out or no longer exists.');
  const remove = (r) => {
    if (window.confirm('Delete this attendance record?')) act(() => attendanceApi.remove(r.id), 'Record deleted.');
  };

  const applyFilters = (e) => { e.preventDefault(); refresh(filters); };
  const clearFilters = () => { const f = { employeeId: '', date: '' }; setFilters(f); refresh(f); };

  const columns = [
    { key: 'id', label: 'ID' },
    { key: 'emp', label: 'Employee ID', render: (r) => attEmp(r) },
    { key: 'date', label: 'Date', render: (r) => fmtDate(r.date) },
    { key: 'in', label: 'Check-in', render: (r) => fmtTime(attIn(r)) },
    { key: 'out', label: 'Check-out', render: (r) => fmtTime(attOut(r)) },
    ...(isAdmin
      ? [{ key: 'actions', label: '', render: (r) => <button className="btn small danger" onClick={() => remove(r)}>Delete</button> }]
      : []),
  ];

  const status = !mine ? 'You have not checked in today.' : attOut(mine) ? `Checked out at ${fmtTime(attOut(mine))}.` : `Checked in at ${fmtTime(attIn(mine))}.`;

  return (
    <>
      <PageHeader title="Attendance" subtitle={isAdmin ? 'All employees' : 'Your records'} />
      <Notice>{error}</Notice>
      <Notice type="success">{ok}</Notice>

      <section className="panel">
        <h2>Today</h2>
        <p>{status}</p>
        <div className="links">
          <button className="btn" onClick={checkIn} disabled={!!mine}>Check in</button>
          <button className="btn secondary" onClick={checkOut} disabled={!mine || !!attOut(mine)}>Check out</button>
        </div>
      </section>

      <section className="panel">
        <h2>Records</h2>
        <form className="filters" onSubmit={applyFilters}>
          {isAdmin && (
            <Field label="Employee ID">
              <input type="number" value={filters.employeeId} onChange={(e) => setFilters({ ...filters, employeeId: e.target.value })} />
            </Field>
          )}
          <Field label="Date">
            <input type="date" value={filters.date} onChange={(e) => setFilters({ ...filters, date: e.target.value })} />
          </Field>
          <button className="btn secondary">Apply</button>
          <button type="button" className="btn ghost" onClick={clearFilters}>Clear</button>
        </form>
        <DataTable columns={columns} rows={rows} empty="No attendance records match." />
      </section>
    </>
  );
}
