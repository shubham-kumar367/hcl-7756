import { createContext, useContext, useState } from 'react';
import { employeesApi } from '../api/services.js';

const AuthContext = createContext(null);
const KEY = 'hrms_user';

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    try { return JSON.parse(localStorage.getItem(KEY)); } catch { return null; }
  });

  const login = async (email, password) => {
    const result = await employeesApi.login({ email, password });
    const { password: _omit, ...safe } = result; // never keep the password in the browser
    localStorage.setItem(KEY, JSON.stringify(safe));
    setUser(safe);
    return safe;
  };

  const logout = () => {
    localStorage.removeItem(KEY);
    setUser(null);
  };

  // Until the backend has a `role` field, every logged-in user is treated as admin.
  const isAdmin = !!user && (!user.role || ['ADMIN', 'HR'].includes(String(user.role).toUpperCase()));

  return <AuthContext.Provider value={{ user, isAdmin, login, logout }}>{children}</AuthContext.Provider>;
}

export const useAuth = () => useContext(AuthContext);
