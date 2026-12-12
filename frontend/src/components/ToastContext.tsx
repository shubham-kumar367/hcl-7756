import { createContext, ReactNode, useCallback, useContext, useMemo, useState } from 'react';
import { AlertCircle, CheckCircle2, Info, X } from 'lucide-react';
import { Toast, ToastContainer } from 'react-bootstrap';

type ToastVariant = 'success' | 'danger' | 'info' | 'warning';

interface ToastItem {
  id: number;
  message: string;
  variant: ToastVariant;
}

interface ToastContextValue {
  showToast: (message: string, variant?: ToastVariant) => void;
}

const ToastContext = createContext<ToastContextValue | undefined>(undefined);

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<ToastItem[]>([]);

  const dismiss = useCallback((id: number) => {
    setToasts((prev) => prev.filter((item) => item.id !== id));
  }, []);

  const showToast = useCallback((message: string, variant: ToastVariant = 'info') => {
    const id = Date.now() + Math.floor(Math.random() * 1000);
    setToasts((prev) => [...prev, { id, message, variant }]);
  }, []);

  const value = useMemo(() => ({ showToast }), [showToast]);

  return (
    <ToastContext.Provider value={value}>
      {children}
      <ToastContainer position="bottom-end" className="p-3 md-toast-container" aria-live="polite">
        {toasts.map((t) => {
          const Icon =
            t.variant === 'success'
              ? CheckCircle2
              : t.variant === 'danger' || t.variant === 'warning'
              ? AlertCircle
              : Info;
          const colorClass =
            t.variant === 'success'
              ? 'text-success'
              : t.variant === 'danger'
              ? 'text-danger'
              : t.variant === 'warning'
              ? 'text-warning'
              : 'text-info';

          return (
            <Toast
              key={t.id}
              onClose={() => dismiss(t.id)}
              delay={4000}
              autohide
              className="md-toast"
            >
              <Toast.Body className="d-flex align-items-center justify-content-between gap-2">
                <div className="d-flex align-items-center gap-2 small">
                  <Icon size={16} className={colorClass} aria-hidden="true" />
                  <span>{t.message}</span>
                </div>
                <button
                  type="button"
                  className="btn btn-sm p-0 border-0 text-muted"
                  onClick={() => dismiss(t.id)}
                  aria-label="Dismiss notification"
                >
                  <X size={14} aria-hidden="true" />
                </button>
              </Toast.Body>
            </Toast>
          );
        })}
      </ToastContainer>
    </ToastContext.Provider>
  );
}

export function useToast(): ToastContextValue {
  const ctx = useContext(ToastContext);
  if (!ctx) {
    throw new Error('useToast must be used within a ToastProvider');
  }
  return ctx;
}
