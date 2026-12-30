import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { AxiosError } from 'axios';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { axiosClient } from '../../../api/axiosClient';
import { ToastProvider } from '../../../components/ToastContext';
import { ThemeProvider } from '../../../theme/ThemeContext';
import { UserProfile } from '../../../types';
import { AdminDashboard } from '../AdminDashboard';

vi.mock('recharts', () => {
  const MockBox = ({ children }: { children?: React.ReactNode }) => <div>{children}</div>;
  return {
    ResponsiveContainer: MockBox,
    AreaChart: MockBox,
    BarChart: MockBox,
    Area: MockBox,
    Bar: MockBox,
    CartesianGrid: MockBox,
    Legend: MockBox,
    Tooltip: MockBox,
    XAxis: MockBox,
    YAxis: MockBox,
  };
});

const adminUser: UserProfile = {
  id: 1,
  fullName: 'Shubham Kumar',
  email: 'admin@medidesk.local',
  phone: null,
  role: 'ADMIN',
  active: true,
  createdAt: '2026-12-01T10:00:00',
  patientProfile: null,
  doctorProfile: null,
};

const receptionistUser: UserProfile = {
  ...adminUser,
  id: 2,
  fullName: 'Priya Nair',
  email: 'reception@medidesk.local',
  role: 'RECEPTIONIST',
};

function createClient() {
  return new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
}

describe('AdminDashboard CSV Export', () => {
  const createObjectUrlSpy = vi.fn(() => 'blob:medidesk-csv');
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

  it('exports daily and revenue CSV reports for ADMIN', async () => {
    const clickSpy = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {});
    const getSpy = vi.spyOn(axiosClient, 'get').mockImplementation(async (url) => {
      if (url === '/api/reports/daily') {
        return {
          data: {
            date: '2026-12-23',
            totalAppointments: 4,
            countsByStatus: {
              BOOKED: 1,
              CONFIRMED: 0,
              CHECKED_IN: 0,
              COMPLETED: 2,
              CANCELLED: 0,
              NO_SHOW: 1,
            },
            noShowCount: 1,
            noShowRate: 25,
            last7Days: [],
          },
        } as never;
      }
      if (url === '/api/reports/revenue') {
        return {
          data: {
            from: '2026-12-17',
            to: '2026-12-23',
            totalInvoices: 2,
            paidInvoices: 1,
            pendingInvoices: 1,
            totalBilledAmount: 1000,
            collectedRevenue: 500,
            pendingAmount: 500,
            totalDiscounts: 0,
            revenueByMethod: { CASH: 0, CARD: 0, UPI: 500 },
            dailyRevenue: [],
          },
        } as never;
      }
      if (url === '/api/admin/feedback/summary') {
        return {
          data: { averageRating: 4.5, totalCount: 4 },
        } as never;
      }
      if (url === '/api/reports/daily/csv') {
        return {
          data: new Blob(['Date,Total Appointments\n2026-12-23,4\n'], { type: 'text/csv' }),
          headers: {
            'content-disposition': 'attachment; filename="daily-appointments-report-2026-12-23.csv"',
          },
        } as never;
      }
      if (url === '/api/reports/revenue/csv') {
        return {
          data: new Blob(['From,To,Total Invoices\n2026-12-17,2026-12-23,2\n'], {
            type: 'text/csv',
          }),
          headers: {
            'content-disposition': 'attachment; filename="revenue-report-2026-12-17-to-2026-12-23.csv"',
          },
        } as never;
      }
      throw new Error(`Unexpected GET ${url}`);
    });

    render(
      <ThemeProvider>
        <QueryClientProvider client={createClient()}>
          <ToastProvider>
            <MemoryRouter>
              <AdminDashboard user={adminUser} />
            </MemoryRouter>
          </ToastProvider>
        </QueryClientProvider>
      </ThemeProvider>
    );

    const dailyBtn = await screen.findByRole('button', { name: /Export Daily CSV/i });
    const revenueBtn = screen.getByRole('button', { name: /Export Revenue CSV/i });

    fireEvent.click(dailyBtn);
    await waitFor(() => {
      expect(getSpy).toHaveBeenCalledWith('/api/reports/daily/csv', expect.objectContaining({ responseType: 'blob' }));
    });
    expect(await screen.findByText('Daily report CSV downloaded.')).toBeInTheDocument();

    fireEvent.click(revenueBtn);
    await waitFor(() => {
      expect(getSpy).toHaveBeenCalledWith('/api/reports/revenue/csv', expect.objectContaining({ responseType: 'blob' }));
    });
    expect(await screen.findByText('Revenue report CSV downloaded.')).toBeInTheDocument();
    expect(clickSpy).toHaveBeenCalledTimes(2);
    expect(revokeObjectUrlSpy).toHaveBeenCalledTimes(2);
  }, 15000);

  it('hides Revenue CSV button for RECEPTIONIST and handles network error on daily export', async () => {
    vi.spyOn(axiosClient, 'get').mockImplementation(async (url) => {
      if (url === '/api/reports/daily') {
        return {
          data: {
            date: '2026-12-23',
            totalAppointments: 0,
            countsByStatus: {
              BOOKED: 0,
              CONFIRMED: 0,
              CHECKED_IN: 0,
              COMPLETED: 0,
              CANCELLED: 0,
              NO_SHOW: 0,
            },
            noShowCount: 0,
            noShowRate: 0,
            last7Days: [],
          },
        } as never;
      }
      if (url === '/api/reports/daily/csv') {
        throw new AxiosError('Network Error', 'ERR_NETWORK');
      }
      throw new Error(`Unexpected GET ${url}`);
    });

    render(
      <ThemeProvider>
        <QueryClientProvider client={createClient()}>
          <ToastProvider>
            <MemoryRouter>
              <AdminDashboard user={receptionistUser} />
            </MemoryRouter>
          </ToastProvider>
        </QueryClientProvider>
      </ThemeProvider>
    );

    const dailyBtn = await screen.findByRole('button', { name: /Export Daily CSV/i });
    expect(screen.queryByRole('button', { name: /Export Revenue CSV/i })).not.toBeInTheDocument();

    fireEvent.click(dailyBtn);
    expect(
      await screen.findByText(/Network error while downloading/i)
    ).toBeInTheDocument();
  });
});
