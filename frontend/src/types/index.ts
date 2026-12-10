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
