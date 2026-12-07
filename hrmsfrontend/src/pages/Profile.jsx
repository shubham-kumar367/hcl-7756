import { useEffect, useState } from 'react';
import { employeesApi } from '../api/services.js';
import { errMsg } from '../api/client.js';
import { useAuth } from '../context/AuthContext.jsx';
import { KeyValue, Notice, PageHeader } from '../components/ui.jsx';

export default function Profile() {
  const { user } = useAuth();
  const [profile, setProfile] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    employeesApi.getById(user.id).then(setProfile).catch((e) => setError(errMsg(e)));
  }, [user.id]);

  return (
    <>
      <PageHeader title="My profile" />
      <Notice>{error}</Notice>
      {profile && <section className="panel"><KeyValue data={profile} /></section>}
    </>
  );
}
