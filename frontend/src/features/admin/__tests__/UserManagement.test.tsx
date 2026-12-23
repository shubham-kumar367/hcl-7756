import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { AxiosError, AxiosHeaders } from 'axios';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { axiosClient } from '../../../api/axiosClient';
import { AuthContext } from '../../../auth/AuthContext';
import { ToastProvider } from '../../../components/ToastContext';
import { UserProfile } from '../../../types';
import { UserManagement } from '../UserManagement';

const adminUser: UserProfile = {
  id: 1,
  fullName: 'Shubham Kumar',
  email: 'admin@medidesk.test',
  phone: '9800000001',
  role: 'ADMIN',
  active: true,
  createdAt: '2026-12-01T09:00:00',
  patientProfile: null,
  doctorProfile: null,
};

const patientUser: UserProfile = {
  id: 5,
  fullName: 'Rohan Verma',
  email: 'patient@medidesk.test',
  phone: '9800000005',
  role: 'PATIENT',
  active: true,
  createdAt: '2026-12-02T10:30:00',
  patientProfile: {
    patientId: 1,
    dateOfBirth: '1996-05-14',
    gender: 'MALE',
    emergencyContact: '9800000099',
  },
  doctorProfile: null,
};

function renderPage() {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });

  return render(
    <QueryClientProvider client={client}>
      <AuthContext.Provider
        value={{
          user: adminUser,
          token: 'test-token',
          isAuthenticated: true,
          isLoading: false,
          login: vi.fn(),
          register: vi.fn(),
          logout: vi.fn(),
          hasRole: (roles) => roles.includes('ADMIN'),
        }}
      >
        <ToastProvider>
          <MemoryRouter>
            <UserManagement />
          </MemoryRouter>
        </ToastProvider>
      </AuthContext.Provider>
    </QueryClientProvider>
  );
}

describe('UserManagement', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it(
    'loads users, filters by PATIENT role, and deactivates a patient via confirmation modal',
    async () => {
      const deactivatedPatient: UserProfile = { ...patientUser, active: false };

      const getSpy = vi.spyOn(axiosClient, 'get').mockResolvedValue({
        data: {
          content: [adminUser, patientUser],
          number: 0,
          size: 10,
          totalElements: 2,
          totalPages: 1,
        },
      } as never);

      const patchSpy = vi.spyOn(axiosClient, 'patch').mockResolvedValue({
        data: deactivatedPatient,
      } as never);

      renderPage();

      expect(await screen.findByText('Rohan Verma')).toBeInTheDocument();
      expect(screen.getByText(/DOB 1996-05-14 • MALE/)).toBeInTheDocument();
      expect(screen.getByRole('button', { name: /Current User/i })).toBeDisabled();

      fireEvent.change(screen.getByLabelText('Filter by role'), {
        target: { value: 'PATIENT' },
      });

      await waitFor(() => {
        expect(getSpy).toHaveBeenCalledWith(
          '/api/admin/users',
          expect.objectContaining({
            params: expect.objectContaining({ role: 'PATIENT', page: 0, size: 10 }),
          })
        );
      });

      const deactivateBtn = await screen.findByRole('button', { name: 'Deactivate' });
      fireEvent.click(deactivateBtn);
      expect(await screen.findByText('Deactivate User Account')).toBeInTheDocument();

      const confirmButtons = screen.getAllByRole('button', { name: 'Deactivate' });
      fireEvent.click(confirmButtons[confirmButtons.length - 1]);

      await waitFor(() => {
        expect(patchSpy).toHaveBeenCalledWith('/api/admin/users/5/status', { active: false });
      });

      expect(await screen.findByText('Deactivated Rohan Verma.')).toBeInTheDocument();
    },
    15000
  );

  it('shows server error alert when status update fails', async () => {
    const inactivePatient: UserProfile = { ...patientUser, active: false };

    vi.spyOn(axiosClient, 'get').mockResolvedValue({
      data: {
        content: [inactivePatient],
        number: 0,
        size: 10,
        totalElements: 1,
        totalPages: 1,
      },
    } as never);

    const serverErr = new AxiosError('Bad Request', 'ERR_BAD_REQUEST', undefined, undefined, {
      status: 400,
      statusText: 'Bad Request',
      headers: new AxiosHeaders(),
      config: { headers: new AxiosHeaders() },
      data: { message: 'Unable to activate user right now' },
    });
    vi.spyOn(axiosClient, 'patch').mockRejectedValue(serverErr);

    renderPage();

    const activateBtn = await screen.findByRole('button', { name: 'Activate' });
    fireEvent.click(activateBtn);

    const modalActivateBtns = screen.getAllByRole('button', { name: 'Activate' });
    fireEvent.click(modalActivateBtns[modalActivateBtns.length - 1]);

    expect(await screen.findByText('Unable to activate user right now')).toBeInTheDocument();
  });
});
