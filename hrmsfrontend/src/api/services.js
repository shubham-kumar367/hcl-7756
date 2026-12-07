import api from './client.js';

const data = (p) => p.then((r) => r.data);

// ---------- hrmsdatabase: /api/v1/employees ----------
export const employeesApi = {
  getAll: () => data(api.get('/api/v1/employees/getall')),
  getById: (id) => data(api.get(`/api/v1/employees/${id}`)),
  add: (body) => data(api.post('/api/v1/employees', body)),
  update: (id, body) => data(api.put(`/api/v1/employees/${id}`, body)),
  remove: (id) => data(api.delete(`/api/v1/employees/${id}`)),
  login: (body) => data(api.post('/api/v1/employees/login', body)),
  // The backend does not reject duplicate emails (and duplicates break login), so check first.
  emailExists: async (email) =>
    (await data(api.get('/api/v1/employees/getall'))).some((e) => e.email?.toLowerCase() === email.trim().toLowerCase()),
};

// ---------- hrmsdatabase: /api/v1/attendance ----------
export const attendanceApi = {
  list: (params) => data(api.get('/api/v1/attendance', { params })),
  getById: (id) => data(api.get(`/api/v1/attendance/${id}`)),
  checkIn: (employeeId) => data(api.post(`/api/v1/attendance/check-in/${employeeId}`)),
  checkOut: (id) => data(api.patch(`/api/v1/attendance/${id}/check-out`)),
  remove: (id) => data(api.delete(`/api/v1/attendance/${id}`)),
};

// ---------- hrmspayroll: /api/payroll ----------
export const payrollApi = {
  addStructure: (body) => data(api.post('/api/payroll/structure', body)),
  getStructure: (employeeId) => data(api.get(`/api/payroll/structure/${employeeId}`)),
  calculate: (params) => data(api.post('/api/payroll/calculate', null, { params })),
  history: (employeeId) => data(api.get(`/api/payroll/history/${employeeId}`)),
  fromAttendance: (params) => data(api.post('/api/payroll/calculate-from-attendance', null, { params })),
};
