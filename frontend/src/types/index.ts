export type Role = 'PATIENT' | 'RECEPTIONIST' | 'DOCTOR' | 'ADMIN';

export type Gender = 'MALE' | 'FEMALE' | 'OTHER';

export interface PatientSummary {
  patientId: number;
  dateOfBirth: string;
  gender: Gender;
  emergencyContact: string | null;
}

export interface DoctorSummary {
  doctorId: number;
  specialization: string;
  qualification: string | null;
  experienceYears: number | null;
  consultationFee: number;
  active: boolean;
}

export interface UserProfile {
  id: number;
  fullName: string;
  email: string;
  phone: string | null;
  role: Role;
  active: boolean;
  createdAt: string;
  patientProfile: PatientSummary | null;
  doctorProfile: DoctorSummary | null;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  user: UserProfile;
}

export interface Doctor {
  id: number;
  userId: number;
  fullName: string;
  email: string;
  phone: string | null;
  specialization: string;
  qualification: string | null;
  experienceYears: number | null;
  consultationFee: number;
  active: boolean;
}

export interface Page<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
}

export interface ApiError {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
  correlationId?: string;
}

export interface Availability {
  id: number;
  doctorId: number;
  dayOfWeek: number;
  startTime: string;
  endTime: string;
  slotMinutes: number;
}

export interface DoctorLeave {
  id: number;
  doctorId: number;
  leaveDate: string;
  reason: string | null;
}

export interface Slot {
  doctorId: number;
  slotStart: string;
  slotEnd: string;
  durationMinutes: number;
  available: boolean;
}

export type AppointmentStatus =
  | 'BOOKED'
  | 'CONFIRMED'
  | 'CHECKED_IN'
  | 'COMPLETED'
  | 'CANCELLED'
  | 'NO_SHOW';

export interface Appointment {
  id: number;
  appointmentNo: string;
  doctorId: number;
  patientId: number;
  slotStart: string;
  slotEnd: string;
  status: AppointmentStatus;
  reason: string | null;
  feeSnapshot: number;
  bookedBy: number;
  version: number;
  createdAt: string;
  updatedAt: string;
  feedbackSubmitted: boolean;
  canGiveFeedback: boolean;
}

export interface StatusHistory {
  id: number;
  appointmentId: number;
  oldStatus: string | null;
  newStatus: string;
  changedBy: number;
  note: string | null;
  changedAt: string;
}

export interface PatientListItem {
  id: number;
  userId: number;
  fullName: string;
  email: string;
  phone: string | null;
  dateOfBirth: string;
  gender: Gender;
  active: boolean;
}

export type InvoiceStatus = 'PENDING' | 'PAID' | 'CANCELLED' | 'REFUNDED';

export type PaymentMethod = 'CASH' | 'CARD' | 'UPI';

export interface Payment {
  id: number;
  invoiceId: number;
  amount: number;
  method: PaymentMethod;
  transactionRef: string | null;
  receivedBy: number;
  paidAt: string;
}

export interface Invoice {
  id: number;
  invoiceNo: string;
  appointmentId: number;
  patientId: number;
  doctorId: number;
  consultationFee: number;
  discountAmount: number;
  taxAmount: number;
  totalAmount: number;
  status: InvoiceStatus;
  discountApprovedBy: number | null;
  issuedAt: string;
  version: number;
  payments: Payment[];
}

export interface DailyTrendPoint {
  date: string;
  total: number;
  completed: number;
  cancelled: number;
  noShow: number;
}

export interface DailyReport {
  date: string;
  totalAppointments: number;
  countsByStatus: Record<AppointmentStatus, number>;
  noShowCount: number;
  noShowRate: number;
  last7Days: DailyTrendPoint[];
}

export interface DailyRevenuePoint {
  date: string;
  revenue: number;
  paymentCount: number;
}

export interface RevenueReport {
  from: string;
  to: string;
  totalInvoices: number;
  paidInvoices: number;
  pendingInvoices: number;
  totalBilledAmount: number;
  collectedRevenue: number;
  pendingAmount: number;
  totalDiscounts: number;
  revenueByMethod: Record<PaymentMethod, number>;
  dailyRevenue: DailyRevenuePoint[];
}

export interface Receptionist {
  id: number;
  fullName: string;
  email: string;
  phone: string | null;
  active: boolean;
  createdAt: string;
}

export type FeedbackStatus = 'VISIBLE' | 'HIDDEN';

export interface Feedback {
  id: number;
  appointmentId: number;
  doctorId: number;
  rating: number;
  comment: string | null;
  status: FeedbackStatus;
  canEdit: boolean;
  canDelete: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface PublicFeedback {
  id: number;
  rating: number;
  comment: string | null;
  authorLabel: string;
  createdAt: string;
}

export interface AdminFeedback {
  id: number;
  appointmentId: number;
  doctorId: number;
  rating: number;
  comment: string | null;
  status: FeedbackStatus;
  createdAt: string;
  updatedAt: string;
}

export interface DoctorRating {
  doctorId: number;
  averageRating: number | null;
  ratingCount: number;
  distribution: Record<string, number>;
}

export interface AdminFeedbackSummary {
  averageRating: number | null;
  totalCount: number;
}
