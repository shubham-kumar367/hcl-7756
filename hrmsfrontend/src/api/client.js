import axios from 'axios';

const api = axios.create({ baseURL: import.meta.env.VITE_API_BASE_URL || '' });

export const errMsg = (e) => {
  if (e.response?.data?.message) return e.response.data.message;
  if (e.response?.status) return `Request failed (status ${e.response.status}).`;
  return 'Cannot reach the server. Check that the gateway (8030) and services are running.';
};

export default api;
