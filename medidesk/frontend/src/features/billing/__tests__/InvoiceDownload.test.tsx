import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { AxiosError, AxiosHeaders } from 'axios';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { axiosClient } from '../../../api/axiosClient';
import { useAuth } from '../../../auth/useAuth';
import { ToastProvider } from '../../../components/ToastContext';
import { Invoice, Role, UserProfile } from '../../../types';
import { InvoiceList } from '../InvoiceList';
import { InvoiceView } from '../InvoiceView';

vi.mock('../../../auth/useAuth', () => ({
  useAuth: vi.fn(),
}));

const sampleInvoice: Invoice = {
  id: 42,
  invoiceNo: 'INV-0042',
  appointmentId: 101,
  patientId: 5,
  doctorId: 2,
  consultationFee: 600,
  discountAmount: 50,
  taxAmount: 27.5,
  totalAmount: 577.5,
  status: 'PENDING',
  discountApprovedBy: null,
  issuedAt: '2026-12-10T10:00:00',
  version: 0,
  payments: [],
};

const patientUser: UserProfile = {
  id: 5,
  email: 'patient@medidesk.local',
  fullName: 'Rohan Verma',
  phone: null,
  role: 'PATIENT',
  active: true,
  createdAt: '2026-12-01T10:00:00',
  patientProfile: null,
  doctorProfile: null,
};

const receptionistUser: UserProfile = {
  id: 2,
  email: 'receptionist@medidesk.local',
  fullName: 'Priya Nair',
  phone: null,
  role: 'RECEPTIONIST',
  active: true,
  createdAt: '2026-12-01T10:00:00',
  patientProfile: null,
  doctorProfile: null,
};

function mockAuthValue(user: UserProfile) {
  return {
    user,
    token: 'jwt-token',
    isAuthenticated: true,
    isLoading: false,
    login: vi.fn(),
    register: vi.fn(),
    logout: vi.fn(),
    hasRole: (roles: Role[]) => roles.includes(user.role),
  };
}

function createTestQueryClient() {
  return new QueryClient({
    defaultOptions: {
      queries: {
        retry: false,
      },
    },
  });
}

describe('Invoice PDF Download & Resend UI', () => {
  const createObjectUrlSpy = vi.fn(() => 'blob:medidesk-test-url');
  const revokeObjectUrlSpy = vi.fn();

  beforeEach(() => {
    vi.restoreAllMocks();
    createObjectUrlSpy.mockClear();
    revokeObjectUrlSpy.mockClear();
    Object.defineProperty(URL, 'createObjectURL', {
      configurable: true,
      writable: true,
      value: createObjectUrlSpy,
    });
    Object.defineProperty(URL, 'revokeObjectURL', {
      configurable: true,
      writable: true,
      value: revokeObjectUrlSpy,
    });
  });

  afterEach(() => {
    vi.clearAllMocks();
  });

  it('calls GET /api/invoices/{id}/pdf with blob responseType and triggers download', async () => {
    vi.mocked(useAuth).mockReturnValue(mockAuthValue(patientUser));

    const anchorClickSpy = vi
      .spyOn(HTMLAnchorElement.prototype, 'click')
      .mockImplementation(() => {});

    const getSpy = vi.spyOn(axiosClient, 'get').mockImplementation(async (url) => {
      if (url === '/api/invoices') {
        return {
          data: {
            content: [sampleInvoice],
            number: 0,
            size: 10,
            totalElements: 1,
            totalPages: 1,
          },
        } as never;
      }
      if (url === '/api/invoices/42/pdf') {
        return {
          data: new Blob(['%PDF-1.4\n'], { type: 'application/pdf' }),
          headers: { 'content-disposition': 'attachment; filename="invoice-INV-0042.pdf"' },
        } as never;
      }
      throw new Error(`Unexpected GET ${url}`);
    });

    render(
      <QueryClientProvider client={createTestQueryClient()}>
        <ToastProvider>
          <MemoryRouter initialEntries={['/invoices']}>
            <InvoiceList />
          </MemoryRouter>
        </ToastProvider>
      </QueryClientProvider>
    );

    const downloadBtn = await screen.findByRole('button', {
      name: 'Download PDF for INV-0042',
    });
    fireEvent.click(downloadBtn);

    await waitFor(() => {
      expect(getSpy).toHaveBeenCalledWith('/api/invoices/42/pdf', { responseType: 'blob' });
    });
    await waitFor(() => {
      expect(createObjectUrlSpy).toHaveBeenCalledTimes(1);
      expect(anchorClickSpy).toHaveBeenCalledTimes(1);
      expect(revokeObjectUrlSpy).toHaveBeenCalledWith('blob:medidesk-test-url');
    });
  });

  it('shows a friendly error alert when PDF download fails with 403', async () => {
    vi.mocked(useAuth).mockReturnValue(mockAuthValue(patientUser));

    const forbiddenError = new AxiosError('Request failed with status code 403', 'ERR_BAD_REQUEST', undefined, undefined, {
      status: 403,
      statusText: 'Forbidden',
      headers: new AxiosHeaders(),
      config: { headers: new AxiosHeaders() },
      data: new Blob([JSON.stringify({ message: 'Access denied to this invoice PDF' })], {
        type: 'application/json',
      }),
    });

    vi.spyOn(axiosClient, 'get').mockImplementation(async (url) => {
      if (url === '/api/invoices') {
        return {
          data: {
            content: [sampleInvoice],
            number: 0,
            size: 10,
            totalElements: 1,
            totalPages: 1,
          },
        } as never;
      }
      if (url === '/api/invoices/42/pdf') {
        throw forbiddenError;
      }
      throw new Error(`Unexpected GET ${url}`);
    });

    render(
      <QueryClientProvider client={createTestQueryClient()}>
        <ToastProvider>
          <MemoryRouter initialEntries={['/invoices']}>
            <InvoiceList />
          </MemoryRouter>
        </ToastProvider>
      </QueryClientProvider>
    );

    const downloadBtn = await screen.findByRole('button', {
      name: 'Download PDF for INV-0042',
    });
    fireEvent.click(downloadBtn);

    expect(await screen.findByText('Access denied to this invoice PDF')).toBeInTheDocument();
    expect(downloadBtn).not.toBeDisabled();
  });

  it('shows Email me a copy only for staff roles on InvoiceView and triggers resend', async () => {
    vi.mocked(useAuth).mockReturnValue(mockAuthValue(receptionistUser));

    vi.spyOn(axiosClient, 'get').mockResolvedValue({ data: sampleInvoice } as never);
    const postSpy = vi.spyOn(axiosClient, 'post').mockResolvedValue({
      data: { message: 'Invoice email queued for delivery', invoiceId: 42, invoiceNo: 'INV-0042' },
    } as never);

    render(
      <QueryClientProvider client={createTestQueryClient()}>
        <ToastProvider>
          <MemoryRouter initialEntries={['/invoices/42']}>
            <Routes>
              <Route path="/invoices/:id" element={<InvoiceView />} />
            </Routes>
          </MemoryRouter>
        </ToastProvider>
      </QueryClientProvider>
    );

    const emailBtn = await screen.findByRole('button', { name: /Email me a copy/i });
    fireEvent.click(emailBtn);

    await waitFor(() => {
      expect(postSpy).toHaveBeenCalledWith('/api/invoices/42/resend-email');
    });
    expect(await screen.findByText('Invoice email queued for delivery')).toBeInTheDocument();
  });

  it('hides Email me a copy for PATIENT and handles network failure on InvoiceView download', async () => {
    vi.mocked(useAuth).mockReturnValue(mockAuthValue(patientUser));

    vi.spyOn(axiosClient, 'get').mockImplementation(async (url) => {
      if (url === '/api/invoices/42') {
        return { data: sampleInvoice } as never;
      }
      if (url === '/api/invoices/42/pdf') {
        throw new AxiosError('Network Error', 'ERR_NETWORK');
      }
      throw new Error(`Unexpected GET ${url}`);
    });

    render(
      <QueryClientProvider client={createTestQueryClient()}>
        <ToastProvider>
          <MemoryRouter initialEntries={['/invoices/42']}>
            <Routes>
              <Route path="/invoices/:id" element={<InvoiceView />} />
            </Routes>
          </MemoryRouter>
        </ToastProvider>
      </QueryClientProvider>
    );

    const downloadBtn = await screen.findByRole('button', { name: /Download PDF/i });
    expect(screen.queryByRole('button', { name: /Email me a copy/i })).not.toBeInTheDocument();

    fireEvent.click(downloadBtn);
    expect(
      await screen.findByText(/Network error while downloading the PDF/i)
    ).toBeInTheDocument();
  });
});
