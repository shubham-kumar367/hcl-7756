import { Badge } from 'react-bootstrap';
import { AppointmentStatus } from '../types';

const STATUS_VARIANTS: Record<AppointmentStatus, string> = {
  BOOKED: 'primary',
  CONFIRMED: 'info',
  CHECKED_IN: 'warning',
  COMPLETED: 'success',
  CANCELLED: 'secondary',
  NO_SHOW: 'danger',
};

export function StatusBadge({ status }: { status: AppointmentStatus }) {
  return <Badge bg={STATUS_VARIANTS[status]}>{status.replace('_', ' ')}</Badge>;
}
