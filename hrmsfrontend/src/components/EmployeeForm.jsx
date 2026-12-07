import { useState } from 'react';
import { EMPLOYEE_FIELDS } from '../config/fields.js';
import { Field } from './ui.jsx';

// Used by Signup (passwordRequired) and by Employees (add/edit modal).
export default function EmployeeForm({ initial = {}, onSubmit, submitLabel, passwordRequired = true, confirmPassword = false, busy }) {
  const [form, setForm] = useState({ ...initial, password: '' });
  const [confirm, setConfirm] = useState('');
  const [localError, setLocalError] = useState('');

  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  const submit = (e) => {
    e.preventDefault();
    if (confirmPassword && form.password !== confirm) {
      setLocalError('Passwords do not match.');
      return;
    }
    setLocalError('');
    onSubmit(form);
  };

  return (
    <form onSubmit={submit} className="form-grid">
      {EMPLOYEE_FIELDS.map((f) => (
        <Field key={f.name} label={f.label}>
          <input type={f.type} required={f.required} value={form[f.name] ?? ''} onChange={set(f.name)} />
        </Field>
      ))}
      <Field label={passwordRequired ? 'Password' : 'New password (leave blank to keep current)'}>
        <input type="password" required={passwordRequired} minLength={6} value={form.password} onChange={set('password')} autoComplete="new-password" />
      </Field>
      {confirmPassword && (
        <Field label="Confirm password">
          <input type="password" required value={confirm} onChange={(e) => setConfirm(e.target.value)} autoComplete="new-password" />
        </Field>
      )}
      {localError && <div className="notice error full">{localError}</div>}
      <div className="full">
        <button className="btn" disabled={busy}>{busy ? 'Saving…' : submitLabel}</button>
      </div>
    </form>
  );
}
