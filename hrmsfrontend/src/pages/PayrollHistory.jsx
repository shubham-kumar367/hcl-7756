import { useEffect, useState } from 'react';
import { payrollApi } from '../api/services.js';
import { errMsg } from '../api/client.js';
import { useAuth } from '../context/AuthContext.jsx';
import { DataTable, Field, Notice, PageHeader } from '../components/ui.jsx';
import { MONTHS } from '../utils.js';

const COLUMNS = [
  { key: 'month', label: 'Month', render: (r) => MONTHS[r.month - 1] ?? r.month },
  { key: 'year', label: 'Year' },
  { key: 'totalWorkingDays', label: 'Working days' },
  { key: 'presentDays', label: 'Present' },
  { key: 'absentDays', label: 'Absent' },
  { key: 'grossSalary', label: 'Gross' },
  { key: 'absentDeduction', label: 'Absence deduction' },
  { key: 'pf', label: 'PF' },
  { key: 'esi', label: 'ESI' },
  { key: 'netSalary', label: 'Net salary' },
  { key: 'calculatedAt', label: 'Calculated', render: (r) => (r.calculatedAt ? String(r.calculatedAt).replace('T', ' ').slice(0, 16) : '—') },
];

export default function PayrollHistory() {
  const { user, isAdmin } = useAuth();
  const [empId, setEmpId] = useState(isAdmin ? '' : String(user.id));
  const [rows, setRows] = useState(null);
  const [error, setError] = useState('');

  const load = async (id) => {
    setError('');
    try {
      setRows(await payrollApi.history(id));
    } catch (e) {
      setRows(null);
      setError(errMsg(e));
    }
  };

  useEffect(() => { if (!isAdmin) load(user.id); }, []); // eslint-disable-line react-hooks/exhaustive-deps

  return (
    <>
      <PageHeader title="Payroll history" subtitle={isAdmin ? 'Look up any employee.' : 'Your salary records.'} />
      <Notice>{error}</Notice>

      {isAdmin && (
        <section className="panel">
          <form className="filters" onSubmit={(e) => { e.preventDefault(); load(empId); }}>
            <Field label="Employee ID">
              <input type="number" required min="1" value={empId} onChange={(e) => setEmpId(e.target.value)} />
            </Field>
            <button className="btn secondary">Show history</button>
          </form>
        </section>
      )}

      {rows && <DataTable columns={COLUMNS} rows={rows} empty="No payroll has been calculated for this employee yet." />}
    </>
  );
}
