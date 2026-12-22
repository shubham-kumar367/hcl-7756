import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { AxiosError, AxiosHeaders } from 'axios';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { axiosClient } from '../../../api/axiosClient';
import { ToastProvider } from '../../../components/ToastContext';
import { Receptionist } from '../../../types';
import { ReceptionistManagement } from '../ReceptionistManagement';

const existingRec: Receptionist = {
  id: 2,
  fullName: 'Priya Nair',
  email: 'reception@medidesk.local',
  phone: '9800000002',
  active: true,
  createdAt: '2026-12-01T09:00:00',
};

function createClient() {
  return new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
}

describe('ReceptionistManagement', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('loads receptionists and lets Admin submit the Add Receptionist modal', async () => {
    const createdRec: Receptionist = {
      id: 7,
      fullName: 'Kavita Rao',
      email: 'kavita@medidesk.local',
      phone: '9800000010',
      active: true,
      createdAt: '2026-12-22T10:00:00',
    };

    const getSpy = vi.spyOn(axiosClient, 'get').mockResolvedValue({
      data: {
        content: [existingRec],
        number: 0,
        size: 10,
        totalElements: 1,
        totalPages: 1,
      },
    } as never);

    const postSpy = vi.spyOn(axiosClient, 'post').mockResolvedValue({
      data: createdRec,
    } as never);

    render(
      <QueryClientProvider client={createClient()}>
        <ToastProvider>
          <MemoryRouter>
            <ReceptionistManagement />
          </MemoryRouter>
        </ToastProvider>
      </QueryClientProvider>
    );

    expect(await screen.findByText('Priya Nair')).toBeInTheDocument();
    expect(getSpy).toHaveBeenCalledWith('/api/admin/receptionists', expect.any(Object));

    fireEvent.click(screen.getByRole('button', { name: /Add Receptionist/i }));

    fireEvent.change(screen.getByLabelText('Full Name'), { target: { value: 'Kavita Rao' } });
    fireEvent.change(screen.getByLabelText('Email'), {
      target: { value: 'kavita@medidesk.local' },
    });
    fireEvent.change(screen.getByLabelText('Initial Password'), {
      target: { value: 'Password@123' },
    });
    fireEvent.change(screen.getByLabelText('Phone (optional)'), {
      target: { value: '9800000010' },
    });

    fireEvent.click(screen.getByRole('button', { name: /Create Receptionist/i }));

    await waitFor(() => {
      expect(postSpy).toHaveBeenCalledWith('/api/admin/receptionists', {
        fullName: 'Kavita Rao',
        email: 'kavita@medidesk.local',
        password: 'Password@123',
        phone: '9800000010',
      });
    });

    expect(await screen.findByText('Added receptionist Kavita Rao.')).toBeInTheDocument();
  });

  it('shows server error alert when email is already registered', async () => {
    vi.spyOn(axiosClient, 'get').mockResolvedValue({
      data: {
        content: [existingRec],
        number: 0,
        size: 10,
        totalElements: 1,
        totalPages: 1,
      },
    } as never);

    const conflictErr = new AxiosError('Conflict', 'ERR_BAD_REQUEST', undefined, undefined, {
      status: 409,
      statusText: 'Conflict',
      headers: new AxiosHeaders(),
      config: { headers: new AxiosHeaders() },
      data: { message: 'Email is already registered' },
    });
    vi.spyOn(axiosClient, 'post').mockRejectedValue(conflictErr);

    render(
      <QueryClientProvider client={createClient()}>
        <ToastProvider>
          <MemoryRouter>
            <ReceptionistManagement />
          </MemoryRouter>
        </ToastProvider>
      </QueryClientProvider>
    );

    await screen.findByText('Priya Nair');
    fireEvent.click(screen.getByRole('button', { name: /Add Receptionist/i }));

    fireEvent.change(screen.getByLabelText('Full Name'), { target: { value: 'Priya Nair' } });
    fireEvent.change(screen.getByLabelText('Email'), {
      target: { value: 'reception@medidesk.local' },
    });
    fireEvent.change(screen.getByLabelText('Initial Password'), {
      target: { value: 'Password@123' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Create Receptionist/i }));

    expect(await screen.findByText('Email is already registered')).toBeInTheDocument();
  });
});
