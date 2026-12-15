import { ReactNode } from 'react';
import { Inbox } from 'lucide-react';

interface EmptyStateProps {
  title: string;
  message: string;
  icon?: ReactNode;
  action?: ReactNode;
}

export function EmptyState({ title, message, icon, action }: EmptyStateProps) {
  return (
    <div className="md-empty-state">
      <div className="md-empty-icon" aria-hidden="true">
        {icon ?? <Inbox size={22} />}
      </div>
      <div>
        <div className="fw-semibold">{title}</div>
        <p className="text-muted small mb-0 mt-1">{message}</p>
      </div>
      {action && <div className="mt-1">{action}</div>}
    </div>
  );
}
