import { useEffect, useState } from 'react';
import { employeesApi } from '../api/services.js';
import { errMsg } from '../api/client.js';
import EmployeeForm from '../components/EmployeeForm.jsx';
import { DataTable, Modal, Notice, PageHeader } from '../components/ui.jsx';
import { EMPLOYEE_FIELDS } from '../config/fields.js';

export default function Employees() {
  const [rows, setRows] = useState([]);
  const [query, setQuery] = useState('');
  const [modal, setModal] = useState(null); // { mode: 'add' | 'edit', employee }
  const [error, setError] = useState('');
  const [ok, setOk] = useState('');
  const [busy, setBusy] = useState(false);

  const load = async () => {
    try {
      setRows(await employeesApi.getAll());
    } catch (e) {
      setError(errMsg(e));
    }
  };
  useEffect(() => { load(); }, []);

  const save = async (form) => {
    setBusy(true);
    setError('');
    try {
      const payload = { ...form };
      if (modal.mode === 'add' && (await employeesApi.emailExists(form.email))) {
        setError('An employee with this email already exists.');
        setBusy(false);
        return;
      }
      if (modal.mode === 'edit') {
        if (!payload.password) payload.password = modal.employee.password;
        await employeesApi.update(modal.employee.id, payload);
        setOk('Employee updated.');
      } else {
        await employeesApi.add(payload);
        setOk('Employee added.');
      }
      setModal(null);
      load();
    } catch (e) {
      setError(errMsg(e));
    } finally {
      setBusy(false);
    }
  };

  const remove = async (emp) => {
    if (!window.confirm(`Delete ${emp.name ?? emp.email}? This cannot be undone.`)) return;
    try {
      await employeesApi.remove(emp.id);
      setOk('Employee deleted.');
      load();
    } catch (e) {
      setError(errMsg(e));
    }
  };

  const visible = rows.filter((r) => JSON.stringify(r).toLowerCase().includes(query.toLowerCase()));
  const columns = [
    { key: 'id', label: 'ID' },
    ...EMPLOYEE_FIELDS.map((f) => ({ key: f.name, label: f.label })),
    {
      key: 'actions',
      label: '',
      render: (r) => (
        <div className="row-actions">
          <button className="btn small secondary" onClick={() => { setError(''); setModal({ mode: 'edit', employee: r }); }}>Edit</button>
          <button className="btn small danger" onClick={() => remove(r)}>Delete</button>
        </div>
      ),
    },
  ];

  return (
    <>
      <PageHeader title="Employees" subtitle={`${rows.length} on record`}>
        <input className="search" placeholder="Search employees" value={query} onChange={(e) => setQuery(e.target.value)} />
        <button className="btn" onClick={() => { setError(''); setModal({ mode: 'add', employee: {} }); }}>Add employee</button>
      </PageHeader>
      <Notice>{!modal && error}</Notice>
      <Notice type="success">{ok}</Notice>
      <DataTable columns={columns} rows={visible} empty="No employees found. Add the first one." />

      {modal && (
        <Modal title={modal.mode === 'add' ? 'Add employee' : 'Edit employee'} onClose={() => setModal(null)}>
          <Notice>{error}</Notice>
          <EmployeeForm
            initial={modal.employee}
            passwordRequired={modal.mode === 'add'}
            onSubmit={save}
            submitLabel="Save employee"
            busy={busy}
          />
        </Modal>
      )}
    </>
  );
}
