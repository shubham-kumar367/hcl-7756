import { useState } from 'react';
import { Eye, EyeOff, Stethoscope, UserPlus } from 'lucide-react';
import { Button, Card, Col, Form, InputGroup, Row, Spinner } from 'react-bootstrap';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { z } from 'zod';
import { extractApiErrorMessage } from '../api/axiosClient';
import { useAuth } from '../auth/useAuth';
import { ErrorAlert } from '../components/ErrorAlert';
import { useToast } from '../components/ToastContext';

const registerSchema = z.object({
  fullName: z.string().min(2, 'Full name is required').max(100),
  email: z.string().email('Enter a valid email address').max(120),
  password: z.string().min(8, 'Password must be at least 8 characters').max(72),
  phone: z.string().max(20).optional(),
  dateOfBirth: z.string().min(1, 'Date of birth is required'),
  gender: z.enum(['MALE', 'FEMALE', 'OTHER']),
  emergencyContact: z.string().max(20).optional(),
});

type RegisterFormValues = z.infer<typeof registerSchema>;

export function RegisterPage() {
  const { isAuthenticated, register: registerPatient } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const [serverError, setServerError] = useState<string | null>(null);
  const [showPassword, setShowPassword] = useState(false);

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<RegisterFormValues>({
    resolver: zodResolver(registerSchema),
    defaultValues: {
      gender: 'MALE',
    },
  });

  if (isAuthenticated) {
    return <Navigate to="/dashboard" replace />;
  }

  const onSubmit = async (values: RegisterFormValues) => {
    setServerError(null);
    try {
      await registerPatient(values);
      showToast('Account created. Welcome to MediDesk!', 'success');
      navigate('/dashboard', { replace: true });
    } catch (err) {
      setServerError(extractApiErrorMessage(err, 'Registration failed'));
    }
  };

  return (
    <div className="md-auth-wrapper">
      <Card className="md-auth-card md-auth-card-wide">
        <Card.Body className="p-4 p-sm-5">
          <div className="d-flex align-items-center gap-2 mb-3">
            <span className="md-kpi-icon" aria-hidden="true">
              <Stethoscope size={20} />
            </span>
            <div>
              <div className="fw-bold fs-5 lh-1">MediDesk</div>
              <div className="text-muted small">Patient Self-Registration</div>
            </div>
          </div>

          <h1 className="h4 fw-bold mb-1">Create your patient account</h1>
          <p className="text-muted small mb-4">
            Register to search doctors, book slots, and view billing receipts.
          </p>

          <ErrorAlert message={serverError} />

          <Form onSubmit={handleSubmit(onSubmit)} noValidate>
            <Form.Group className="mb-3" controlId="regFullName">
              <Form.Label className="small fw-semibold">Full Name</Form.Label>
              <Form.Control
                type="text"
                autoComplete="name"
                placeholder="Rohan Verma"
                isInvalid={Boolean(errors.fullName)}
                {...register('fullName')}
              />
              <Form.Control.Feedback type="invalid">{errors.fullName?.message}</Form.Control.Feedback>
            </Form.Group>

            <Row>
              <Col md={6}>
                <Form.Group className="mb-3" controlId="regEmail">
                  <Form.Label className="small fw-semibold">Email</Form.Label>
                  <Form.Control
                    type="email"
                    autoComplete="email"
                    placeholder="rohan@example.com"
                    isInvalid={Boolean(errors.email)}
                    {...register('email')}
                  />
                  <Form.Control.Feedback type="invalid">{errors.email?.message}</Form.Control.Feedback>
                </Form.Group>
              </Col>
              <Col md={6}>
                <Form.Group className="mb-3" controlId="regPhone">
                  <Form.Label className="small fw-semibold">Phone</Form.Label>
                  <Form.Control
                    type="tel"
                    autoComplete="tel"
                    placeholder="9800000000"
                    isInvalid={Boolean(errors.phone)}
                    {...register('phone')}
                  />
                  <Form.Control.Feedback type="invalid">{errors.phone?.message}</Form.Control.Feedback>
                </Form.Group>
              </Col>
            </Row>

            <Form.Group className="mb-3" controlId="regPassword">
              <Form.Label className="small fw-semibold">Password</Form.Label>
              <InputGroup hasValidation>
                <Form.Control
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="new-password"
                  placeholder="Minimum 8 characters"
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
              <Form.Text className="text-muted">Use at least 8 characters.</Form.Text>
            </Form.Group>

            <Row>
              <Col md={6}>
                <Form.Group className="mb-3" controlId="regDob">
                  <Form.Label className="small fw-semibold">Date of Birth</Form.Label>
                  <Form.Control
                    type="date"
                    isInvalid={Boolean(errors.dateOfBirth)}
                    {...register('dateOfBirth')}
                  />
                  <Form.Control.Feedback type="invalid">
                    {errors.dateOfBirth?.message}
                  </Form.Control.Feedback>
                </Form.Group>
              </Col>
              <Col md={6}>
                <Form.Group className="mb-3" controlId="regGender">
                  <Form.Label className="small fw-semibold">Gender</Form.Label>
                  <Form.Select isInvalid={Boolean(errors.gender)} {...register('gender')}>
                    <option value="MALE">Male</option>
                    <option value="FEMALE">Female</option>
                    <option value="OTHER">Other</option>
                  </Form.Select>
                  <Form.Control.Feedback type="invalid">{errors.gender?.message}</Form.Control.Feedback>
                </Form.Group>
              </Col>
            </Row>

            <Form.Group className="mb-4" controlId="regEmergencyContact">
              <Form.Label className="small fw-semibold">Emergency Contact (optional)</Form.Label>
              <Form.Control
                type="tel"
                placeholder="9800000099"
                isInvalid={Boolean(errors.emergencyContact)}
                {...register('emergencyContact')}
              />
              <Form.Control.Feedback type="invalid">
                {errors.emergencyContact?.message}
              </Form.Control.Feedback>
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
                  <span>Creating account...</span>
                </>
              ) : (
                <>
                  <UserPlus size={16} aria-hidden="true" />
                  <span>Create Account</span>
                </>
              )}
            </Button>
          </Form>

          <div className="mt-4 text-center small text-muted">
            Already have an account? <Link to="/login">Sign in</Link>
          </div>
        </Card.Body>
      </Card>
    </div>
  );
}
