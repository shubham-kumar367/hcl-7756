import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { employeesApi } from '../api/services.js';
import { errMsg } from '../api/client.js';
import EmployeeForm from '../components/EmployeeForm.jsx';
import { Notice } from '../components/ui.jsx';

export default function Signup() {
  const navigate = useNavigate();
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const submit = async (form) => {
    setBusy(true);
    setError('');
    try {
      if (await employeesApi.emailExists(form.email)) {
        setError('An account with this email already exists.');
        return;
      }
      await employeesApi.add(form);
      navigate('/login', { state: { registered: true } });
    } catch (e) {
      setError(e.response?.status === 409 ? 'An account with this email already exists.' : errMsg(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="auth">
      <div className="auth-card wide">
        <h1>Create your account</h1>
        <Notice>{error}</Notice>
        <EmployeeForm onSubmit={submit} submitLabel="Create account" confirmPassword busy={busy} />
        <p className="muted">Already registered? <Link to="/login">Log in</Link></p>
      </div>
    </div>
  );
}
