import { axiosClient } from './axiosClient';
import { Availability, DoctorLeave, Slot } from '../types';

export interface CreateAvailabilityPayload {
  dayOfWeek: number;
  startTime: string;
  endTime: string;
  slotMinutes: number;
}

export interface CreateLeavePayload {
  leaveDate: string;
  reason?: string;
}

export const schedulingApi = {
  getSlots: async (doctorId: number, date: string): Promise<Slot[]> => {
    const { data } = await axiosClient.get<Slot[]>(`/api/doctors/${doctorId}/slots`, {
      params: { date },
    });
    return data;
  },

  getAvailability: async (doctorId: number): Promise<Availability[]> => {
    const { data } = await axiosClient.get<Availability[]>(`/api/doctors/${doctorId}/availability`);
    return data;
  },

  addAvailability: async (
    doctorId: number,
    payload: CreateAvailabilityPayload
  ): Promise<Availability> => {
    const { data } = await axiosClient.post<Availability>(
      `/api/doctors/${doctorId}/availability`,
      payload
    );
    return data;
  },

  deleteAvailability: async (doctorId: number, availabilityId: number): Promise<void> => {
    await axiosClient.delete(`/api/doctors/${doctorId}/availability/${availabilityId}`);
  },

  getLeaves: async (doctorId: number): Promise<DoctorLeave[]> => {
    const { data } = await axiosClient.get<DoctorLeave[]>(`/api/doctors/${doctorId}/leaves`);
    return data;
  },

  addLeave: async (doctorId: number, payload: CreateLeavePayload): Promise<DoctorLeave> => {
    const { data } = await axiosClient.post<DoctorLeave>(
      `/api/doctors/${doctorId}/leaves`,
      payload
    );
    return data;
  },

  deleteLeave: async (doctorId: number, leaveId: number): Promise<void> => {
    await axiosClient.delete(`/api/doctors/${doctorId}/leaves/${leaveId}`);
  },
};
