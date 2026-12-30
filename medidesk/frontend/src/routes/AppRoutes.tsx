import { Navigate, Route, Routes } from 'react-router-dom';
import { ProtectedRoute } from '../auth/ProtectedRoute';
import { DoctorManagement } from '../features/admin/DoctorManagement';
import { FeedbackModeration } from '../features/admin/FeedbackModeration';
import { ReceptionistManagement } from '../features/admin/ReceptionistManagement';
import { UserManagement } from '../features/admin/UserManagement';
import { AppointmentDetail } from '../features/appointments/AppointmentDetail';
import { AppointmentList } from '../features/appointments/AppointmentList';
import { InvoiceList } from '../features/billing/InvoiceList';
import { InvoiceView } from '../features/billing/InvoiceView';
import { DoctorSearch } from '../features/booking/DoctorSearch';
import { SlotPicker } from '../features/booking/SlotPicker';
import { DashboardHomePage } from '../pages/DashboardHomePage';
import { DoctorSchedulePage } from '../pages/DoctorSchedulePage';
import { LoginPage } from '../pages/LoginPage';
import { NotFoundPage } from '../pages/NotFoundPage';
import { RegisterPage } from '../pages/RegisterPage';
import { UnauthorizedPage } from '../pages/UnauthorizedPage';

export function AppRoutes() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />
      <Route path="/unauthorized" element={<UnauthorizedPage />} />

      <Route element={<ProtectedRoute />}>
        <Route path="/dashboard" element={<DashboardHomePage />} />
        <Route path="/doctors" element={<DoctorSearch />} />
        <Route path="/doctors/:doctorId/slots" element={<SlotPicker />} />
        <Route path="/appointments" element={<AppointmentList />} />
        <Route path="/appointments/:id" element={<AppointmentDetail />} />
        <Route path="/invoices" element={<InvoiceList />} />
        <Route path="/invoices/:id" element={<InvoiceView />} />
      </Route>

      <Route element={<ProtectedRoute allowedRoles={['DOCTOR']} />}>
        <Route path="/doctor/schedule" element={<DoctorSchedulePage />} />
      </Route>

      <Route element={<ProtectedRoute allowedRoles={['DOCTOR', 'ADMIN']} />}>
        <Route path="/doctors/:doctorId/schedule" element={<DoctorSchedulePage />} />
      </Route>

      <Route element={<ProtectedRoute allowedRoles={['ADMIN']} />}>
        <Route path="/admin/doctors" element={<DoctorManagement />} />
        <Route path="/admin/receptionists" element={<ReceptionistManagement />} />
        <Route path="/admin/users" element={<UserManagement />} />
        <Route path="/admin/feedback" element={<FeedbackModeration />} />
      </Route>

      <Route path="/" element={<Navigate to="/dashboard" replace />} />
      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  );
}
