import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Plus, Search, Stethoscope } from 'lucide-react';
import {
  Button,
  Card,
  Col,
  Container,
  Form,
  InputGroup,
  Modal,
  Row,
  Spinner,
  Table,
} from 'react-bootstrap';
import { Link } from 'react-router-dom';
import { z } from 'zod';
import { doctorApi } from '../../api/doctorApi';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { EmptyState } from '../../components/EmptyState';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { Pagination } from '../../components/Pagination';
import { useToast } from '../../components/ToastContext';
import { useDebounce } from '../../hooks/useDebounce';
import { Doctor } from '../../types';
import { formatCurrency } from '../../utils/currency';

const createDoctorSchema = z.object({
  fullName: z.string().min(2, 'Full name is required').max(100),
  email: z.string().email('Valid email is required').max(120),
  password: z.string().min(8, 'Password must be at least 8 characters').max(72),
  phone: z.string().max(20).optional(),
  specialization: z.string().min(2, 'Specialization is required').max(80),
  qualification: z.string().max(120).optional(),
  experienceYears: z.coerce.number().int().min(0, 'Must be 0 or more'),
  consultationFee: z.coerce.number().min(0, 'Must be 0 or more'),
});

const editDoctorSchema = z.object({
  fullName: z.string().min(2, 'Full name is required').max(100),
  phone: z.string().max(20).optional(),
  specialization: z.string().min(2, 'Specialization is required').max(80),
  qualification: z.string().max(120).optional(),
  experienceYears: z.coerce.number().int().min(0, 'Must be 0 or more'),
  consultationFee: z.coerce.number().min(0, 'Must be 0 or more'),
  active: z.boolean(),
});

type CreateDoctorForm = z.infer<typeof createDoctorSchema>;
type EditDoctorForm = z.infer<typeof editDoctorSchema>;

export function DoctorManagement() {
  const queryClient = useQueryClient();
  const { showToast } = useToast();
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const debouncedSearch = useDebounce(search, 350);

  const [showCreate, setShowCreate] = useState(false);
  const [editingDoctor, setEditingDoctor] = useState<Doctor | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const { data, isLoading, error, refetch } = useQuery({
    queryKey: ['admin-doctors', debouncedSearch, page],
    queryFn: () => doctorApi.listAdminDoctors({ specialization: debouncedSearch, page, size: 10 }),
  });

  const createForm = useForm<CreateDoctorForm>({
    resolver: zodResolver(createDoctorSchema),
    defaultValues: { experienceYears: 0, consultationFee: 500 },
  });

  const editForm = useForm<EditDoctorForm>({
    resolver: zodResolver(editDoctorSchema),
  });

  const createMutation = useMutation({
    mutationFn: doctorApi.createDoctor,
    onSuccess: (created) => {
      queryClient.invalidateQueries({ queryKey: ['admin-doctors'] });
      queryClient.invalidateQueries({ queryKey: ['doctors'] });
      createForm.reset({ experienceYears: 0, consultationFee: 500 });
      setShowCreate(false);
      setActionError(null);
      showToast(`Added ${created.fullName}.`, 'success');
    },
    onError: (err) => setActionError(extractApiErrorMessage(err, 'Failed to create doctor')),
  });

  const updateMutation = useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: EditDoctorForm }) =>
      doctorApi.updateDoctor(id, payload),
    onSuccess: (updated) => {
      queryClient.invalidateQueries({ queryKey: ['admin-doctors'] });
      queryClient.invalidateQueries({ queryKey: ['doctors'] });
      setEditingDoctor(null);
      setActionError(null);
      showToast(`Updated ${updated.fullName}.`, 'success');
    },
    onError: (err) => setActionError(extractApiErrorMessage(err, 'Failed to update doctor')),
  });

  const openEditModal = (doc: Doctor) => {
    setActionError(null);
    setEditingDoctor(doc);
    editForm.reset({
      fullName: doc.fullName,
      phone: doc.phone ?? '',
      specialization: doc.specialization,
      qualification: doc.qualification ?? '',
      experienceYears: doc.experienceYears ?? 0,
      consultationFee: doc.consultationFee,
      active: doc.active,
    });
  };

  return (
    <Container fluid="xl" className="py-4 px-3 px-lg-4">
      <div className="md-page-header">
        <div>
          <h1 className="h3 fw-bold mb-1">Doctor Management</h1>
          <p className="text-muted small mb-0">
            Create doctor accounts, update consultation fees, and manage active status.
          </p>
        </div>
        <div className="d-flex flex-wrap gap-2 align-items-center">
          <Form.Label htmlFor="adminDoctorFilter" className="visually-hidden">
            Filter doctors by specialization
          </Form.Label>
          <InputGroup size="sm" className="md-search-box">
            <InputGroup.Text aria-hidden="true">
              <Search size={15} />
            </InputGroup.Text>
            <Form.Control
              id="adminDoctorFilter"
              type="search"
              placeholder="Filter specialization..."
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
            />
          </InputGroup>
          <Button
            variant="primary"
            size="sm"
            className="d-inline-flex align-items-center gap-1"
            onClick={() => {
              setActionError(null);
              setShowCreate(true);
            }}
          >
            <Plus size={15} aria-hidden="true" />
            <span>Add Doctor</span>
          </Button>
        </div>
      </div>

      {error && (
        <ErrorAlert
          message={extractApiErrorMessage(error, 'Failed to load doctors')}
          onRetry={() => refetch()}
        />
      )}

      {isLoading ? (
        <Card>
          <Loader variant="table" rows={5} label="Loading doctors..." />
        </Card>
      ) : (
        <Card>
          <Card.Body className="p-0">
            <div className="md-table-wrap">
              <Table hover className="md-table align-middle">
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>Doctor</th>
                    <th>Specialization</th>
                    <th>Experience</th>
                    <th>Fee</th>
                    <th>Status</th>
                    <th className="text-end">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {data?.content.map((doc) => (
                    <tr key={doc.id}>
                      <td>{doc.id}</td>
                      <td>
                        <div className="fw-semibold">{doc.fullName}</div>
                        <div className="small text-muted">{doc.email}</div>
                      </td>
                      <td>
                        <div>{doc.specialization}</div>
                        {doc.qualification && (
                          <div className="small text-muted">{doc.qualification}</div>
                        )}
                      </td>
                      <td>{doc.experienceYears ?? 0} yrs</td>
                      <td className="fw-medium">{formatCurrency(doc.consultationFee)}</td>
                      <td>
                        <span
                          className={`md-status-badge ${
                            doc.active ? 'md-status-completed' : 'md-status-cancelled'
                          }`}
                        >
                          {doc.active ? 'Active' : 'Inactive'}
                        </span>
                      </td>
                      <td className="text-end">
                        <div className="d-inline-flex gap-2">
                          <Link
                            to={`/doctors/${doc.id}/schedule`}
                            className="btn btn-sm btn-outline-secondary"
                          >
                            Schedule
                          </Link>
                          <Button
                            size="sm"
                            variant="outline-primary"
                            onClick={() => openEditModal(doc)}
                          >
                            Edit
                          </Button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </Table>
            </div>
            {data?.content.length === 0 && (
              <EmptyState
                icon={<Stethoscope size={24} />}
                title="No doctors found"
                message="Add a doctor account or adjust your specialization filter."
              />
            )}
          </Card.Body>
        </Card>
      )}

      {data && <Pagination page={data.number} totalPages={data.totalPages} onPageChange={setPage} />}

      <Modal show={showCreate} onHide={() => setShowCreate(false)} centered>
        <Modal.Header closeButton>
          <Modal.Title className="fs-5 fw-semibold">Add New Doctor</Modal.Title>
        </Modal.Header>
        <Form onSubmit={createForm.handleSubmit((v) => createMutation.mutate(v))} noValidate>
          <Modal.Body>
            <ErrorAlert message={actionError} />
            <Form.Group className="mb-2" controlId="createDocFullName">
              <Form.Label className="small fw-semibold">Full Name</Form.Label>
              <Form.Control
                isInvalid={Boolean(createForm.formState.errors.fullName)}
                {...createForm.register('fullName')}
              />
              <Form.Control.Feedback type="invalid">
                {createForm.formState.errors.fullName?.message}
              </Form.Control.Feedback>
            </Form.Group>
            <Row>
              <Col md={6}>
                <Form.Group className="mb-2" controlId="createDocEmail">
                  <Form.Label className="small fw-semibold">Email</Form.Label>
                  <Form.Control
                    type="email"
                    isInvalid={Boolean(createForm.formState.errors.email)}
                    {...createForm.register('email')}
                  />
                  <Form.Control.Feedback type="invalid">
                    {createForm.formState.errors.email?.message}
                  </Form.Control.Feedback>
                </Form.Group>
              </Col>
              <Col md={6}>
                <Form.Group className="mb-2" controlId="createDocPhone">
                  <Form.Label className="small fw-semibold">Phone</Form.Label>
                  <Form.Control {...createForm.register('phone')} />
                </Form.Group>
              </Col>
            </Row>
            <Form.Group className="mb-2" controlId="createDocPassword">
              <Form.Label className="small fw-semibold">Initial Password</Form.Label>
              <Form.Control
                type="password"
                isInvalid={Boolean(createForm.formState.errors.password)}
                {...createForm.register('password')}
              />
              <Form.Control.Feedback type="invalid">
                {createForm.formState.errors.password?.message}
              </Form.Control.Feedback>
            </Form.Group>
            <Row>
              <Col md={6}>
                <Form.Group className="mb-2" controlId="createDocSpecialization">
                  <Form.Label className="small fw-semibold">Specialization</Form.Label>
                  <Form.Control
                    isInvalid={Boolean(createForm.formState.errors.specialization)}
                    {...createForm.register('specialization')}
                  />
                  <Form.Control.Feedback type="invalid">
                    {createForm.formState.errors.specialization?.message}
                  </Form.Control.Feedback>
                </Form.Group>
              </Col>
              <Col md={6}>
                <Form.Group className="mb-2" controlId="createDocQualification">
                  <Form.Label className="small fw-semibold">Qualification</Form.Label>
                  <Form.Control {...createForm.register('qualification')} />
                </Form.Group>
              </Col>
            </Row>
            <Row>
              <Col md={6}>
                <Form.Group className="mb-2" controlId="createDocExperience">
                  <Form.Label className="small fw-semibold">Experience (years)</Form.Label>
                  <Form.Control
                    type="number"
                    isInvalid={Boolean(createForm.formState.errors.experienceYears)}
                    {...createForm.register('experienceYears')}
                  />
                </Form.Group>
              </Col>
              <Col md={6}>
                <Form.Group className="mb-2" controlId="createDocFee">
                  <Form.Label className="small fw-semibold">Consultation Fee (INR)</Form.Label>
                  <Form.Control
                    type="number"
                    step="0.01"
                    isInvalid={Boolean(createForm.formState.errors.consultationFee)}
                    {...createForm.register('consultationFee')}
                  />
                </Form.Group>
              </Col>
            </Row>
          </Modal.Body>
          <Modal.Footer>
            <Button variant="outline-secondary" onClick={() => setShowCreate(false)}>
              Cancel
            </Button>
            <Button
              type="submit"
              variant="primary"
              disabled={createMutation.isPending}
              className="d-inline-flex align-items-center gap-2"
            >
              {createMutation.isPending && <Spinner animation="border" size="sm" aria-hidden="true" />}
              <span>{createMutation.isPending ? 'Saving...' : 'Create Doctor'}</span>
            </Button>
          </Modal.Footer>
        </Form>
      </Modal>

      <Modal show={Boolean(editingDoctor)} onHide={() => setEditingDoctor(null)} centered>
        <Modal.Header closeButton>
          <Modal.Title className="fs-5 fw-semibold">Edit Doctor #{editingDoctor?.id}</Modal.Title>
        </Modal.Header>
        <Form
          onSubmit={editForm.handleSubmit((values) => {
            if (editingDoctor) {
              updateMutation.mutate({ id: editingDoctor.id, payload: values });
            }
          })}
          noValidate
        >
          <Modal.Body>
            <ErrorAlert message={actionError} />
            <Form.Group className="mb-2" controlId="editDocFullName">
              <Form.Label className="small fw-semibold">Full Name</Form.Label>
              <Form.Control
                isInvalid={Boolean(editForm.formState.errors.fullName)}
                {...editForm.register('fullName')}
              />
            </Form.Group>
            <Row>
              <Col md={6}>
                <Form.Group className="mb-2" controlId="editDocPhone">
                  <Form.Label className="small fw-semibold">Phone</Form.Label>
                  <Form.Control {...editForm.register('phone')} />
                </Form.Group>
              </Col>
              <Col md={6}>
                <Form.Group className="mb-2" controlId="editDocSpecialization">
                  <Form.Label className="small fw-semibold">Specialization</Form.Label>
                  <Form.Control
                    isInvalid={Boolean(editForm.formState.errors.specialization)}
                    {...editForm.register('specialization')}
                  />
                </Form.Group>
              </Col>
            </Row>
            <Form.Group className="mb-2" controlId="editDocQualification">
              <Form.Label className="small fw-semibold">Qualification</Form.Label>
              <Form.Control {...editForm.register('qualification')} />
            </Form.Group>
            <Row>
              <Col md={6}>
                <Form.Group className="mb-2" controlId="editDocExperience">
                  <Form.Label className="small fw-semibold">Experience (years)</Form.Label>
                  <Form.Control type="number" {...editForm.register('experienceYears')} />
                </Form.Group>
              </Col>
              <Col md={6}>
                <Form.Group className="mb-2" controlId="editDocFee">
                  <Form.Label className="small fw-semibold">Consultation Fee (INR)</Form.Label>
                  <Form.Control type="number" step="0.01" {...editForm.register('consultationFee')} />
                </Form.Group>
              </Col>
            </Row>
            <Form.Check
              type="switch"
              id="doctor-active-switch"
              label="Active"
              className="mt-2"
              {...editForm.register('active')}
            />
          </Modal.Body>
          <Modal.Footer>
            <Button variant="outline-secondary" onClick={() => setEditingDoctor(null)}>
              Cancel
            </Button>
            <Button
              type="submit"
              variant="primary"
              disabled={updateMutation.isPending}
              className="d-inline-flex align-items-center gap-2"
            >
              {updateMutation.isPending && <Spinner animation="border" size="sm" aria-hidden="true" />}
              <span>{updateMutation.isPending ? 'Saving...' : 'Save Changes'}</span>
            </Button>
          </Modal.Footer>
        </Form>
      </Modal>
    </Container>
  );
}
