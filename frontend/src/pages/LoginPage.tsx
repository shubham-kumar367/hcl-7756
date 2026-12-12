import { useState } from 'react';
import { Eye, EyeOff, LogIn, Stethoscope } from 'lucide-react';
import { Button, Card, Form, InputGroup, Spinner } from 'react-bootstrap';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { z } from 'zod';
import { extractApiErrorMessage } from '../api/axiosClient';
import { useAuth } from '../auth/useAuth';
import { ErrorAlert } from '../components/ErrorAlert';
import { useToast } from '../components/ToastContext';

const loginSchema = z.object({
  email: z.string().email('Enter a valid email address'),
  password: z.string().min(1, 'Password is required'),
});

type LoginFormValues = z.infer<typeof loginSchema>;

export function LoginPage() {
  const { isAuthenticated, login } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const location = useLocation();
  const [serverError, setServerError] = useState<string | null>(null);
  const [showPassword, setShowPassword] = useState(false);

  const from =
    (location.state as { from?: { pathname?: string } } | null)?.from?.pathname || '/dashboard';

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<LoginFormValues>({
    resolver: zodResolver(loginSchema),
  });

  if (isAuthenticated) {
    return <Navigate to="/dashboard" replace />;
  }

  const onSubmit = async (values: LoginFormValues) => {
    setServerError(null);
    try {
      await login(values);
      showToast('Signed in to MediDesk.', 'success');
      navigate(from, { replace: true });
    } catch (err) {
      setServerError(extractApiErrorMessage(err, 'Invalid email or password'));
    }
  };

  return (
    <div className="md-auth-wrapper">
      <Card className="md-auth-card">
        <Card.Body className="p-4 p-sm-5">
          <div className="d-flex align-items-center gap-2 mb-3">
            <span className="md-kpi-icon" aria-hidden="true">
              <Stethoscope size={20} />
            </span>
            <div>
              <div className="fw-bold fs-5 lh-1">MediDesk</div>
              <div className="text-muted small">Clinic Appointment &amp; Billing</div>
            </div>
          </div>

          <h1 className="h4 fw-bold mb-1">Welcome back</h1>
          <p className="text-muted small mb-4">
            Sign in with your clinic account to manage visits and invoices.
          </p>

          <ErrorAlert message={serverError} />

          <Form onSubmit={handleSubmit(onSubmit)} noValidate>
            <Form.Group className="mb-3" controlId="loginEmail">
              <Form.Label className="small fw-semibold">Email address</Form.Label>
              <Form.Control
                type="email"
                autoComplete="email"
                placeholder="you@medidesk.local"
                isInvalid={Boolean(errors.email)}
                {...register('email')}
              />
              <Form.Control.Feedback type="invalid">{errors.email?.message}</Form.Control.Feedback>
            </Form.Group>

            <Form.Group className="mb-4" controlId="loginPassword">
              <Form.Label className="small fw-semibold">Password</Form.Label>
              <InputGroup hasValidation>
                <Form.Control
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="current-password"
                  placeholder="Enter password"
                  isInvalid={Boolean(errors.password)}
                  {...register('password')}
                />
                <Button
                  type="button"
                  variant="outline-secondary"
                  onClick={() => setShowPassword((prev) => !prev)}
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                >
                  {showPassword ? <EyeOff size={16} aria-hidden="true" /> : <Eye size={16} aria-hidden="true" />}
                </Button>
                <Form.Control.Feedback type="invalid">
                  {errors.password?.message}
                </Form.Control.Feedback>
              </InputGroup>
            </Form.Group>

            <Button
              type="submit"
              variant="primary"
              className="w-100 d-inline-flex align-items-center justify-content-center gap-2"
              disabled={isSubmitting}
            >
              {isSubmitting ? (
                <>
                  <Spinner animation="border" size="sm" aria-hidden="true" />
                  <span>Signing in...</span>
                </>
              ) : (
                <>
                  <LogIn size={16} aria-hidden="true" />
                  <span>Sign In</span>
                </>
              )}
            </Button>
          </Form>

          <div className="mt-4 text-center small text-muted">
            New patient? <Link to="/register">Create an account</Link>
          </div>
        </Card.Body>
      </Card>
    </div>
  );
}
