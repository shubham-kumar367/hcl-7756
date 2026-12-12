import { ReactNode } from 'react';
import {
  Ban,
  Calendar,
  CheckCircle2,
  Clock,
  RotateCcw,
  UserCheck,
  UserX,
} from 'lucide-react';
import { AppointmentStatus, InvoiceStatus } from '../types';

export type BadgeStatus = AppointmentStatus | InvoiceStatus;

interface StatusStyle {
  label: string;
  className: string;
  icon: ReactNode;
}

const STATUS_META: Record<BadgeStatus, StatusStyle> = {
  BOOKED: {
    label: 'Booked',
    className: 'md-status-booked',
    icon: <Calendar size={12} aria-hidden="true" />,
  },
  CONFIRMED: {
    label: 'Confirmed',
    className: 'md-status-confirmed',
    icon: <CheckCircle2 size={12} aria-hidden="true" />,
  },
  CHECKED_IN: {
    label: 'Checked In',
    className: 'md-status-checked_in',
    icon: <UserCheck size={12} aria-hidden="true" />,
  },
  COMPLETED: {
    label: 'Completed',
    className: 'md-status-completed',
    icon: <CheckCircle2 size={12} aria-hidden="true" />,
  },
  CANCELLED: {
    label: 'Cancelled',
    className: 'md-status-cancelled',
    icon: <Ban size={12} aria-hidden="true" />,
  },
  NO_SHOW: {
    label: 'No Show',
    className: 'md-status-no_show',
    icon: <UserX size={12} aria-hidden="true" />,
  },
  PENDING: {
    label: 'Pending',
    className: 'md-status-pending',
    icon: <Clock size={12} aria-hidden="true" />,
  },
  PAID: {
    label: 'Paid',
    className: 'md-status-paid',
    icon: <CheckCircle2 size={12} aria-hidden="true" />,
  },
  REFUNDED: {
    label: 'Refunded',
    className: 'md-status-refunded',
    icon: <RotateCcw size={12} aria-hidden="true" />,
  },
};

export function StatusBadge({ status }: { status: BadgeStatus }) {
  const meta = STATUS_META[status];
  return (
    <span className={`md-status-badge ${meta.className}`}>
      {meta.icon}
      <span>{meta.label}</span>
    </span>
  );
}
