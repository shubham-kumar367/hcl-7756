import { axiosClient } from './axiosClient';
import { Invoice, InvoiceStatus, Page, PaymentMethod } from '../types';
import { parseContentDispositionFilename } from '../utils/fileDownload';

export interface ApplyDiscountPayload {
  discountAmount: number;
}

export interface RecordPaymentPayload {
  amount: number;
  method: PaymentMethod;
  transactionRef?: string;
}

export const billingApi = {
  listInvoices: async (params: {
    status?: InvoiceStatus | '';
    page?: number;
    size?: number;
  }): Promise<Page<Invoice>> => {
    const { data } = await axiosClient.get<Page<Invoice>>('/api/invoices', {
      params: {
        status: params.status || undefined,
        page: params.page ?? 0,
        size: params.size ?? 10,
      },
    });
    return data;
  },

  getInvoice: async (id: number): Promise<Invoice> => {
    const { data } = await axiosClient.get<Invoice>(`/api/invoices/${id}`);
    return data;
  },

  applyDiscount: async (id: number, payload: ApplyDiscountPayload): Promise<Invoice> => {
    const { data } = await axiosClient.patch<Invoice>(`/api/invoices/${id}/discount`, payload);
    return data;
  },

  recordPayment: async (id: number, payload: RecordPaymentPayload): Promise<Invoice> => {
    const { data } = await axiosClient.post<Invoice>(`/api/invoices/${id}/payments`, payload);
    return data;
  },

  downloadPdf: async (
    id: number,
    invoiceNo?: string
  ): Promise<{ blob: Blob; filename: string }> => {
    const fallback = invoiceNo ? `invoice-${invoiceNo}.pdf` : `invoice-${id}.pdf`;
    const response = await axiosClient.get<Blob>(`/api/invoices/${id}/pdf`, {
      responseType: 'blob',
    });
    const disposition = response.headers?.['content-disposition'] as string | undefined;
    const filename = parseContentDispositionFilename(disposition, fallback);
    return { blob: response.data, filename };
  },

  resendEmail: async (
    id: number
  ): Promise<{ message: string; invoiceId?: number; invoiceNo?: string }> => {
    const { data } = await axiosClient.post<{
      message: string;
      invoiceId?: number;
      invoiceNo?: string;
    }>(`/api/invoices/${id}/resend-email`);
    return data;
  },
};
