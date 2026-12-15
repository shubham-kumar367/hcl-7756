import { axiosClient } from './axiosClient';
import { AuthResponse, Gender, UserProfile } from '../types';

export interface LoginPayload {
  email: string;
  password: string;
}

export interface RegisterPayload {
  fullName: string;
  email: string;
  password: string;
  phone?: string;
  dateOfBirth: string;
  gender: Gender;
  emergencyContact?: string;
}

export const authApi = {
  login: async (payload: LoginPayload): Promise<AuthResponse> => {
    const { data } = await axiosClient.post<AuthResponse>('/api/auth/login', payload);
    return data;
  },

  register: async (payload: RegisterPayload): Promise<AuthResponse> => {
    const { data } = await axiosClient.post<AuthResponse>('/api/auth/register', payload);
    return data;
  },

  getMe: async (): Promise<UserProfile> => {
    const { data } = await axiosClient.get<UserProfile>('/api/users/me');
    return data;
  },
};
