import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { axiosClient } from '../../../api/axiosClient';
import { AuthContext } from '../../../auth/AuthContext';
import { ToastProvider } from '../../../components/ToastContext';
import { ThemeProvider } from '../../../theme/ThemeContext';
import { Appointment, Doctor, UserProfile } from '../../../types';
import { DoctorSearch } from '../../booking/DoctorSearch';
import { AppointmentList } from '../AppointmentList';
import { FeedbackModal } from '../FeedbackModal';

const patientUser: UserProfile = {
  id: 5,
  fullName: 'Rohan Verma',
  email: 'patient@medidesk.local',
  phone: '9800000005',
  role: 'PATIENT',
  active: true,
  createdAt: '2026-12-01T10:00:00',
  patientProfile: {
    patientId: 1,
    dateOfBirth: '1996-05-14',
    gender: 'MALE',
    emergencyContact: null,
  },
  doctorProfile: null,
};

function renderWithProviders(ui: React.ReactElement) {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <ThemeProvider>
      <QueryClientProvider client={client}>
        <AuthContext.Provider
          value={{
            user: patientUser,
            token: 'test-token',
            isAuthenticated: true,
            isLoading: false,
            login: vi.fn(),
            register: vi.fn(),
            logout: vi.fn(),
            hasRole: (roles) => roles.includes('PATIENT'),
          }}
        >
          <ToastProvider>
            <MemoryRouter>{ui}</MemoryRouter>
          </ToastProvider>
        </AuthContext.Provider>
      </QueryClientProvider>
    </ThemeProvider>
  );
}

describe('Feedback Workflow & Doctor Ratings UI', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it(
    'shows "Rate your visit" button only when canGiveFeedback is true',
    async () => {
      const eligibleAppt: Appointment = {
        id: 101,
        appointmentNo: 'APT-ELIG-1',
        doctorId: 1,
        patientId: 1,
        slotStart: '2026-12-28T10:00:00',
        slotEnd: '2026-12-28T10:30:00',
        status: 'COMPLETED',
        reason: 'Follow-up',
        feeSnapshot: 500,
        bookedBy: 5,
        version: 1,
        createdAt: '2026-12-27T09:00:00',
        updatedAt: '2026-12-28T10:30:00',
        feedbackSubmitted: false,
        canGiveFeedback: true,
      };
      const ineligibleAppt: Appointment = {
        ...eligibleAppt,
        id: 102,
        appointmentNo: 'APT-UPCOMING-2',
        status: 'BOOKED',
        feedbackSubmitted: false,
        canGiveFeedback: false,
      };

      vi.spyOn(axiosClient, 'get').mockResolvedValue({
        data: {
          content: [eligibleAppt, ineligibleAppt],
          number: 0,
          size: 10,
          totalElements: 2,
          totalPages: 1,
        },
      } as never);

      renderWithProviders(<AppointmentList />);

      expect(await screen.findByText('APT-ELIG-1')).toBeInTheDocument();
      expect(screen.getByText('APT-UPCOMING-2')).toBeInTheDocument();
      expect(screen.getAllByRole('button', { name: /Rate your visit/i })).toHaveLength(1);
    },
    15000
  );

  it('validates FeedbackModal rating and submits feedback with toast confirmation', async () => {
    const postSpy = vi.spyOn(axiosClient, 'post').mockResolvedValue({
      data: {
        id: 9,
        appointmentId: 101,
        doctorId: 1,
        rating: 5,
        comment: 'Very clear explanation',
        status: 'VISIBLE',
        canEdit: true,
        canDelete: true,
        createdAt: '2026-12-30T11:00:00',
        updatedAt: '2026-12-30T11:00:00',
      },
    } as never);

    renderWithProviders(
      <FeedbackModal
        show={true}
        appointmentId={101}
        appointmentNo="APT-ELIG-1"
        onClose={vi.fn()}
      />
    );

    fireEvent.click(screen.getByRole('button', { name: /Submit Feedback/i }));
    expect(await screen.findByText(/Please select a star rating/i)).toBeInTheDocument();
    expect(postSpy).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole('radio', { name: '5 stars' }));
    fireEvent.change(screen.getByLabelText(/Comments/i), {
      target: { value: 'Very clear explanation' },
    });
    expect(screen.getByText('22 / 500')).toBeInTheDocument();
    expect(
      screen.getByText(/Do not include phone numbers or personal details/i)
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Submit Feedback/i }));

    await waitFor(() => {
      expect(postSpy).toHaveBeenCalledWith('/api/appointments/101/feedback', {
        rating: 5,
        comment: 'Very clear explanation',
      });
    });
    expect(await screen.findByText('Thanks for your feedback')).toBeInTheDocument();
  });

  it('merges bulk doctor ratings on DoctorSearch and displays "No ratings yet" when count is 0', async () => {
    const doc1: Doctor = {
      id: 1,
      userId: 3,
      fullName: 'Dr. Vikram Sharma',
      email: 'dr.sharma@medidesk.local',
      phone: '9800000003',
      specialization: 'General Medicine',
      qualification: 'MBBS, MD',
      experienceYears: 8,
      consultationFee: 500,
      active: true,
    };
    const doc2: Doctor = {
      ...doc1,
      id: 2,
      userId: 4,
      fullName: 'Dr. Ananya Kapoor',
      specialization: 'Pediatrics',
    };

    const getSpy = vi.spyOn(axiosClient, 'get').mockImplementation(async (url) => {
      if (url === '/api/doctors') {
        return {
          data: {
            content: [doc1, doc2],
            number: 0,
            size: 9,
            totalElements: 2,
            totalPages: 1,
          },
        } as never;
      }
      if (url === '/api/doctors/ratings') {
        return {
          data: [
            {
              doctorId: 1,
              averageRating: 4.6,
              ratingCount: 23,
              distribution: { '5': 15, '4': 7, '3': 1, '2': 0, '1': 0 },
            },
            {
              doctorId: 2,
              averageRating: null,
              ratingCount: 0,
              distribution: { '5': 0, '4': 0, '3': 0, '2': 0, '1': 0 },
            },
          ],
        } as never;
      }
      throw new Error(`Unexpected GET ${url}`);
    });

    renderWithProviders(<DoctorSearch />);

    expect(await screen.findByText('Dr. Vikram Sharma')).toBeInTheDocument();
    expect(await screen.findByText('4.6')).toBeInTheDocument();
    expect(screen.getByText('(23)')).toBeInTheDocument();
    expect(screen.getByText('No ratings yet')).toBeInTheDocument();

    expect(getSpy).toHaveBeenCalledWith('/api/doctors/ratings', {
      params: { doctorIds: '1,2' },
    });
  });
});
