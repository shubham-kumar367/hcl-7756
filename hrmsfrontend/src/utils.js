export const today = () => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
};

export const empName = (e) => e?.name ?? e?.fullName ?? e?.email ?? '—';

// Attendance helpers: tolerate different field names in your Attendance entity.
export const attEmp = (a) => a.employeeId ?? a.employee?.id ?? a.empId ?? '—';
export const attIn = (a) => a.checkInTime ?? a.checkIn ?? a.checkInDateTime ?? null;
export const attOut = (a) => a.checkOutTime ?? a.checkOut ?? a.checkOutDateTime ?? null;

export const fmtTime = (v) => {
  if (!v) return '—';
  if (Array.isArray(v)) return v.slice(v.length >= 5 ? 3 : 0, v.length >= 5 ? 6 : 3).map((n) => String(n).padStart(2, '0')).join(':');
  if (typeof v === 'string' && v.includes('T')) return new Date(v).toLocaleTimeString();
  return String(v);
};

export const fmtDate = (v) => {
  if (!v) return '—';
  if (Array.isArray(v)) return v.slice(0, 3).map((n, i) => (i ? String(n).padStart(2, '0') : n)).join('-');
  return String(v);
};

export const label = (k) => k.replace(/([A-Z])/g, ' $1').replace(/^./, (c) => c.toUpperCase());

export const MONTHS = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];
