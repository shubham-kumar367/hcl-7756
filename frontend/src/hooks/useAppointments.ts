import { useQuery } from '@tanstack/react-query';
import { appointmentApi } from '../api/appointmentApi';
import { AppointmentStatus } from '../types';

export function useAppointments(params: {
  status?: AppointmentStatus | '';
  date?: string;
  doctorId?: number;
  page?: number;
  size?: number;
}) {
  return useQuery({
    queryKey: ['appointments', params],
    queryFn: () => appointmentApi.list(params),
  });
}
