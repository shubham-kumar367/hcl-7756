import { axiosClient } from './axiosClient';
import {
  AdminFeedback,
  AdminFeedbackSummary,
  DoctorRating,
  Feedback,
  FeedbackStatus,
  Page,
  PublicFeedback,
} from '../types';

export interface FeedbackPayload {
  rating: number;
  comment?: string;
}

export const feedbackApi = {
  submitFeedback: async (appointmentId: number, payload: FeedbackPayload): Promise<Feedback> => {
    const { data } = await axiosClient.post<Feedback>(
      `/api/appointments/${appointmentId}/feedback`,
      payload
    );
    return data;
  },

  getAppointmentFeedback: async (appointmentId: number): Promise<Feedback> => {
    const { data } = await axiosClient.get<Feedback>(
      `/api/appointments/${appointmentId}/feedback`
    );
    return data;
  },

  updateFeedback: async (appointmentId: number, payload: FeedbackPayload): Promise<Feedback> => {
    const { data } = await axiosClient.put<Feedback>(
      `/api/appointments/${appointmentId}/feedback`,
      payload
    );
    return data;
  },

  deleteFeedback: async (appointmentId: number): Promise<void> => {
    await axiosClient.delete(`/api/appointments/${appointmentId}/feedback`);
  },

  getDoctorRating: async (doctorId: number): Promise<DoctorRating> => {
    const { data } = await axiosClient.get<DoctorRating>(`/api/doctors/${doctorId}/rating`);
    return data;
  },

  getDoctorRatingsBulk: async (doctorIds: number[]): Promise<DoctorRating[]> => {
    if (doctorIds.length === 0) return [];
    const { data } = await axiosClient.get<DoctorRating[]>('/api/doctors/ratings', {
      params: { doctorIds: doctorIds.join(',') },
    });
    return data;
  },

  getPublicDoctorFeedback: async (
    doctorId: number,
    params: { page?: number; size?: number } = {}
  ): Promise<Page<PublicFeedback>> => {
    const { data } = await axiosClient.get<Page<PublicFeedback>>(
      `/api/doctors/${doctorId}/feedback`,
      {
        params: {
          page: params.page ?? 0,
          size: params.size ?? 5,
        },
      }
    );
    return data;
  },

  listAdminFeedback: async (params: {
    doctorId?: number;
    rating?: number;
    page?: number;
    size?: number;
  }): Promise<Page<AdminFeedback>> => {
    const { data } = await axiosClient.get<Page<AdminFeedback>>('/api/admin/feedback', {
      params: {
        doctorId: params.doctorId || undefined,
        rating: params.rating || undefined,
        page: params.page ?? 0,
        size: params.size ?? 10,
      },
    });
    return data;
  },

  updateVisibility: async (id: number, status: FeedbackStatus): Promise<AdminFeedback> => {
    const { data } = await axiosClient.patch<AdminFeedback>(`/api/feedback/${id}/visibility`, {
      status,
    });
    return data;
  },

  getAdminSummary: async (): Promise<AdminFeedbackSummary> => {
    const { data } = await axiosClient.get<AdminFeedbackSummary>('/api/admin/feedback/summary');
    return data;
  },
};
