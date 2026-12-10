import { axiosClient } from './axiosClient';
import {
  Appointment,
  AppointmentStatus,
  Page,
  PatientListItem,
  StatusHistory,
} from '../types';

export interface BookAppointmentPayload {
  doctorId: number;
  patientId?: number;
  slotStart: string;
  reason?: string;
}

export interface ChangeStatusPayload {
  status: AppointmentStatus;
  note?: string;
}

export interface ReschedulePayload {
  newSlotStart: string;
  reason?: string;
}

export const appointmentApi = {
  book: async (payload: BookAppointmentPayload): Promise<Appointment> => {
    const { data } = await axiosClient.post<Appointment>('/api/appointments', payload);
    return data;
  },

  list: async (params: {
    status?: AppointmentStatus | '';
    date?: string;
    doctorId?: number;
    page?: number;
    size?: number;
  }): Promise<Page<Appointment>> => {
    const { data } = await axiosClient.get<Page<Appointment>>('/api/appointments', {
      params: {
        status: params.status || undefined,
        date: params.date || undefined,
        doctorId: params.doctorId || undefined,
        page: params.page ?? 0,
        size: params.size ?? 10,
      },
    });
    return data;
  },

  getById: async (id: number): Promise<Appointment> => {
    const { data } = await axiosClient.get<Appointment>(`/api/appointments/${id}`);
    return data;
  },

  changeStatus: async (id: number, payload: ChangeStatusPayload): Promise<Appointment> => {
    const { data } = await axiosClient.patch<Appointment>(`/api/appointments/${id}/status`, payload);
    return data;
  },

  reschedule: async (id: number, payload: ReschedulePayload): Promise<Appointment> => {
    const { data } = await axiosClient.post<Appointment>(
      `/api/appointments/${id}/reschedule`,
      payload
    );
    return data;
  },

  getHistory: async (id: number): Promise<StatusHistory[]> => {
    const { data } = await axiosClient.get<StatusHistory[]>(`/api/appointments/${id}/history`);
    return data;
  },

  searchPatients: async (query?: string): Promise<Page<PatientListItem>> => {
    const { data } = await axiosClient.get<Page<PatientListItem>>('/api/patients', {
      params: { query: query || undefined, size: 50 },
    });
    return data;
  },
};
