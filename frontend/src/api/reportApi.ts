import { axiosClient } from './axiosClient';
import { DailyReport, RevenueReport } from '../types';

export const reportApi = {
  getDailyReport: async (date?: string): Promise<DailyReport> => {
    const { data } = await axiosClient.get<DailyReport>('/api/reports/daily', {
      params: { date: date || undefined },
    });
    return data;
  },

  getRevenueReport: async (from?: string, to?: string): Promise<RevenueReport> => {
    const { data } = await axiosClient.get<RevenueReport>('/api/reports/revenue', {
      params: {
        from: from || undefined,
        to: to || undefined,
      },
    });
    return data;
  },
};
