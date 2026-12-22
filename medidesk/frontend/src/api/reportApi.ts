import { axiosClient } from './axiosClient';
import { DailyReport, RevenueReport } from '../types';
import { parseContentDispositionFilename } from '../utils/fileDownload';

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

  exportDailyCsv: async (date?: string): Promise<{ blob: Blob; filename: string }> => {
    const response = await axiosClient.get<Blob>('/api/reports/daily/csv', {
      params: { date: date || undefined },
      responseType: 'blob',
    });
    const fallback = `daily-appointments-report-${date || 'today'}.csv`;
    const disposition = response.headers?.['content-disposition'] as string | undefined;
    return {
      blob: response.data,
      filename: parseContentDispositionFilename(disposition, fallback),
    };
  },

  exportRevenueCsv: async (
    from?: string,
    to?: string
  ): Promise<{ blob: Blob; filename: string }> => {
    const response = await axiosClient.get<Blob>('/api/reports/revenue/csv', {
      params: {
        from: from || undefined,
        to: to || undefined,
      },
      responseType: 'blob',
    });
    const fallback = `revenue-report-${from || 'start'}-to-${to || 'end'}.csv`;
    const disposition = response.headers?.['content-disposition'] as string | undefined;
    return {
      blob: response.data,
      filename: parseContentDispositionFilename(disposition, fallback),
    };
  },
};
