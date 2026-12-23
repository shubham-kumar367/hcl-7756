import { axiosClient } from './axiosClient';
import { Page, Role, UserProfile } from '../types';

export interface ListAdminUsersParams {
  role?: Role | '';
  active?: boolean;
  query?: string;
  page?: number;
  size?: number;
}

export const adminUserApi = {
  listUsers: async (params: ListAdminUsersParams): Promise<Page<UserProfile>> => {
    const { data } = await axiosClient.get<Page<UserProfile>>('/api/admin/users', {
      params: {
        role: params.role || undefined,
        active: params.active !== undefined ? params.active : undefined,
        query: params.query || undefined,
        page: params.page ?? 0,
        size: params.size ?? 10,
      },
    });
    return data;
  },

  updateUserStatus: async (id: number, active: boolean): Promise<UserProfile> => {
    const { data } = await axiosClient.patch<UserProfile>(`/api/admin/users/${id}/status`, {
      active,
    });
    return data;
  },
};
