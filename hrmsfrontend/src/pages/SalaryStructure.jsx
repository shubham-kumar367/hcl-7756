import { useState } from 'react';
import { payrollApi } from '../api/services.js';
import { errMsg } from '../api/client.js';
import { Field, KeyValue, Notice, PageHeader } from '../components/ui.jsx';
import { SALARY_FIELDS } from '../config/fields.js';

export default function SalaryStructure() {
  const [empId, setEmpId] = useState('');
  const [existing, setExisting] = useState(null); // the structure loaded from the server, if any
  const [form, setForm] = useState(null);
  const [error, setError] = useState('');
  const [ok, setOk] = useState('');
  const [busy, setBusy] = useState(false);

  const load = async (e) => {
    e.preventDefault();
    setError(''); setOk(''); setBusy(true);
    try {
      const data = await payrollApi.getStructure(empId);
      if (data && typeof data === 'object') {
        setExisting(data);
        setForm(Object.fromEntries(SALARY_FIELDS.map((f) => [f.name, data[f.name] ?? ''])));
      } else {
        setExisting(null);
        setForm(Object.fromEntries(SALARY_FIELDS.map((f) => [f.name, ''])));
        setOk('No salary structure yet for this employee. Fill in the form to create one.');
      }
    } catch (err) {
      if ([404, 500].includes(err.response?.status)) { // payroll service throws a 500 when no structure exists
        setExisting(null);
        setForm(Object.fromEntries(SALARY_FIELDS.map((f) => [f.name, ''])));
        setOk('No salary structure yet for this employee. Fill in the form to create one.');
      } else {
        setForm(null);
        setError(errMsg(err));
      }
    } finally {
      setBusy(false);
    }
  };

  const save = async (e) => {
    e.preventDefault();
    setError(''); setOk(''); setBusy(true);
    try {
      const body = { ...(existing ?? {}), employeeId: Number(empId) };
      SALARY_FIELDS.forEach((f) => { body[f.name] = form[f.name] === '' ? 0 : Number(form[f.name]); });
      setExisting(await payrollApi.addStructure(body));
      setOk('Salary structure saved.');
    } catch (err) {
      setError(err.response?.status === 500
        ? 'The salary structure could not be saved. One may already exist for this employee, or a required value is missing.'
        : errMsg(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <PageHeader title="Salary structure" subtitle="Look up an employee, then create or update their pay components." />
      <Notice>{error}</Notice>
      <Notice type="success">{ok}</Notice>

      <section className="panel">
        <form className="filters" onSubmit={load}>
          <Field label="Employee ID">
            <input type="number" required min="1" value={empId} onChange={(e) => setEmpId(e.target.value)} />
          </Field>
          <button className="btn secondary" disabled={busy}>Load structure</button>
        </form>
      </section>

      {existing && (
        <section className="panel">
          <h2>Employee {empId}</h2>
          <p className="muted">This structure is saved. The payroll service allows one structure per employee and does not support editing it.</p>
          <KeyValue data={existing} />
        </section>
      )}

      {form && !existing && (
        <section className="panel">
          <h2>Employee {empId}</h2>
          <form className="form-grid" onSubmit={save}>
            {SALARY_FIELDS.map((f) => (
              <Field key={f.name} label={f.label}>
                <input type="number" step="0.01" min="0" required={f.required} value={form[f.name]} onChange={(e) => setForm({ ...form, [f.name]: e.target.value })} />
              </Field>
            ))}
            <div className="full"><button className="btn" disabled={busy}>Save structure</button></div>
          </form>
        </section>
      )}
    </>
  );
}
