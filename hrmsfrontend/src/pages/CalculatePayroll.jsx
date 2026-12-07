import { useState } from 'react';
import { attendanceApi, payrollApi } from '../api/services.js';
import { errMsg } from '../api/client.js';
import { Field, KeyValue, Notice, PageHeader } from '../components/ui.jsx';
import { MONTHS, fmtDate } from '../utils.js';

const now = new Date();

function MonthYear({ form, set }) {
  return (
    <>
      <Field label="Month">
        <select value={form.month} onChange={set('month')}>
          {MONTHS.map((m, i) => <option key={m} value={i + 1}>{m}</option>)}
        </select>
      </Field>
      <Field label="Year">
        <input type="number" required value={form.year} onChange={set('year')} />
      </Field>
    </>
  );
}

export default function CalculatePayroll() {
  const base = { month: now.getMonth() + 1, year: now.getFullYear(), totalWorkingDays: 26 };
  const [manual, setManual] = useState({ ...base, employeeId: '', presentDays: '' });
  const [auto, setAuto] = useState({ ...base, empId: '' });
  const [result, setResult] = useState(null);
  const [info, setInfo] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const set = (state, setState) => (k) => (e) => setState({ ...state, [k]: e.target.value });

  // Counts the employee's attendance records for the chosen month, then uses the manual calculation endpoint.
  const fromAttendance = async () => {
    const records = await attendanceApi.list({ employeeId: auto.empId });
    const prefix = `${auto.year}-${String(auto.month).padStart(2, '0')}`;
    const present = records.filter((r) => fmtDate(r.date).startsWith(prefix)).length;
    if (present > Number(auto.totalWorkingDays)) {
      throw { clientMessage: `Found ${present} attendance records in ${prefix}, which is more than the ${auto.totalWorkingDays} working days entered.` };
    }
    const payroll = await payrollApi.calculate({
      employeeId: auto.empId,
      month: auto.month,
      year: auto.year,
      totalWorkingDays: auto.totalWorkingDays,
      presentDays: present,
    });
    setInfo(`Counted ${present} present day(s) in ${prefix} from attendance records.`);
    return payroll;
  };

  const run = (fn) => async (e) => {
    e.preventDefault();
    setError(''); setInfo(''); setResult(null); setBusy(true);
    try {
      setResult(await fn());
    } catch (err) {
      setError(
        err.clientMessage ??
          (err.response?.status === 500
            ? 'Payroll could not be calculated. Check that the employee has a salary structure, that payroll was not already calculated for this month, and that present days do not exceed working days.'
            : errMsg(err))
      );
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <PageHeader title="Run payroll" subtitle="Calculate a month's salary from entered days or from recorded attendance." />
      <Notice>{error}</Notice>
      <Notice type="success">{info}</Notice>

      <div className="two-col">
        <section className="panel">
          <h2>From attendance</h2>
          <p className="muted">Counts the employee's recorded check-ins for the chosen month.</p>
          <form className="form-grid" onSubmit={run(fromAttendance)}>
            <Field label="Employee ID">
              <input type="number" required min="1" value={auto.empId} onChange={set(auto, setAuto)('empId')} />
            </Field>
            <Field label="Total working days">
              <input type="number" required min="1" max="31" value={auto.totalWorkingDays} onChange={set(auto, setAuto)('totalWorkingDays')} />
            </Field>
            <MonthYear form={auto} set={set(auto, setAuto)} />
            <div className="full"><button className="btn" disabled={busy}>Calculate from attendance</button></div>
          </form>
        </section>

        <section className="panel">
          <h2>Manual entry</h2>
          <p className="muted">Enter the present days yourself.</p>
          <form className="form-grid" onSubmit={run(() => payrollApi.calculate(manual))}>
            <Field label="Employee ID">
              <input type="number" required min="1" value={manual.employeeId} onChange={set(manual, setManual)('employeeId')} />
            </Field>
            <Field label="Total working days">
              <input type="number" required min="1" max="31" value={manual.totalWorkingDays} onChange={set(manual, setManual)('totalWorkingDays')} />
            </Field>
            <Field label="Present days">
              <input type="number" required min="0" max="31" value={manual.presentDays} onChange={set(manual, setManual)('presentDays')} />
            </Field>
            <MonthYear form={manual} set={set(manual, setManual)} />
            <div className="full"><button className="btn" disabled={busy}>Calculate salary</button></div>
          </form>
        </section>
      </div>

      {result && (
        <section className="panel">
          <h2>Result</h2>
          <KeyValue data={result} />
        </section>
      )}
    </>
  );
}
