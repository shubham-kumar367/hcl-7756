import { axiosClient } from './axiosClient';
import { Doctor, Page } from '../types';

export interface CreateDoctorPayload {
  fullName: string;
  email: string;
  password: string;
  phone?: string;
  specialization: string;
  qualification?: string;
  experienceYears?: number;
  consultationFee: number;
}

export interface UpdateDoctorPayload {
  fullName?: string;
  phone?: string;
  specialization?: string;
  qualification?: string;
  experienceYears?: number;
  consultationFee?: number;
  active?: boolean;
}

export const doctorApi = {
  searchDoctors: async (params: {
    specialization?: string;
    page?: number;
    size?: number;
  }): Promise<Page<Doctor>> => {
    const { data } = await axiosClient.get<Page<Doctor>>('/api/doctors', {
      params: {
        specialization: params.specialization || undefined,
        page: params.page ?? 0,
        size: params.size ?? 9,
      },
    });
    return data;
  },

  listAdminDoctors: async (params: {
    specialization?: string;
    page?: number;
    size?: number;
  }): Promise<Page<Doctor>> => {
    const { data } = await axiosClient.get<Page<Doctor>>('/api/admin/doctors', {
      params: {
        specialization: params.specialization || undefined,
        page: params.page ?? 0,
        size: params.size ?? 10,
      },
    });
    return data;
  },

  getDoctorById: async (id: number): Promise<Doctor> => {
    const { data } = await axiosClient.get<Doctor>(`/api/doctors/${id}`);
    return data;
  },

  createDoctor: async (payload: CreateDoctorPayload): Promise<Doctor> => {
    const { data } = await axiosClient.post<Doctor>('/api/admin/doctors', payload);
    return data;
  },

  updateDoctor: async (id: number, payload: UpdateDoctorPayload): Promise<Doctor> => {
    const { data } = await axiosClient.put<Doctor>(`/api/admin/doctors/${id}`, payload);
    return data;
  },
};
