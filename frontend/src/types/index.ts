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
