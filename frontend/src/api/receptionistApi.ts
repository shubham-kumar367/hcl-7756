import { axiosClient } from './axiosClient';
import { Page, Receptionist } from '../types';

export interface CreateReceptionistPayload {
  fullName: string;
  email: string;
  password: string;
  phone?: string;
}

export interface UpdateReceptionistPayload {
  fullName?: string;
  phone?: string;
  active?: boolean;
}

export const receptionistApi = {
  listReceptionists: async (params: {
    query?: string;
    page?: number;
    size?: number;
  }): Promise<Page<Receptionist>> => {
    const { data } = await axiosClient.get<Page<Receptionist>>('/api/admin/receptionists', {
      params: {
        query: params.query || undefined,
        page: params.page ?? 0,
        size: params.size ?? 10,
      },
    });
    return data;
  },

  createReceptionist: async (payload: CreateReceptionistPayload): Promise<Receptionist> => {
    const { data } = await axiosClient.post<Receptionist>('/api/admin/receptionists', payload);
    return data;
  },

  updateReceptionist: async (
    id: number,
    payload: UpdateReceptionistPayload
  ): Promise<Receptionist> => {
    const { data } = await axiosClient.put<Receptionist>(`/api/admin/receptionists/${id}`, payload);
    return data;
  },
};
