import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Badge, Button, Card, Col, Container, Form, Modal, Row, Table } from 'react-bootstrap';
import { Link } from 'react-router-dom';
import { z } from 'zod';
import { doctorApi } from '../../api/doctorApi';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { Pagination } from '../../components/Pagination';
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
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const debouncedSearch = useDebounce(search, 350);

  const [showCreate, setShowCreate] = useState(false);
  const [editingDoctor, setEditingDoctor] = useState<Doctor | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const { data, isLoading, error } = useQuery({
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
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['admin-doctors'] });
      queryClient.invalidateQueries({ queryKey: ['doctors'] });
      createForm.reset({ experienceYears: 0, consultationFee: 500 });
      setShowCreate(false);
      setActionError(null);
    },
    onError: (err) => setActionError(extractApiErrorMessage(err, 'Failed to create doctor')),
  });

  const updateMutation = useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: EditDoctorForm }) =>
      doctorApi.updateDoctor(id, payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['admin-doctors'] });
      queryClient.invalidateQueries({ queryKey: ['doctors'] });
      setEditingDoctor(null);
      setActionError(null);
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
    <Container className="py-4">
      <Row className="align-items-center mb-4 g-3">
        <Col md={6}>
          <h2 className="fw-bold mb-1">Doctor Management</h2>
          <p className="text-muted mb-0">Create doctor accounts, update fees, and manage active status.</p>
        </Col>
        <Col md={4}>
          <Form.Control
            type="search"
            placeholder="Filter by specialization..."
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }}
          />
        </Col>
        <Col md={2} className="text-md-end">
          <Button
            variant="primary"
            className="w-100"
            onClick={() => {
              setActionError(null);
              setShowCreate(true);
            }}
          >
            + Add Doctor
          </Button>
        </Col>
      </Row>

      {error && <ErrorAlert message={extractApiErrorMessage(error, 'Failed to load doctors')} />}

      {isLoading ? (
        <Loader label="Loading doctors..." />
      ) : (
        <Card className="border-0 shadow-sm">
          <Card.Body className="p-0">
            <Table responsive hover className="mb-0 align-middle">
              <thead className="table-light">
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
                    <td>{formatCurrency(doc.consultationFee)}</td>
                    <td>
                      <Badge bg={doc.active ? 'success' : 'secondary'}>
                        {doc.active ? 'Active' : 'Inactive'}
                      </Badge>
                    </td>
                    <td className="text-end">
                      <Link
                        to={`/doctors/${doc.id}/schedule`}
                        className="btn btn-sm btn-outline-secondary me-2"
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
                    </td>
                  </tr>
                ))}
                {data?.content.length === 0 && (
                  <tr>
                    <td colSpan={7} className="text-center py-4 text-muted">
                      No doctors found.
                    </td>
                  </tr>
                )}
              </tbody>
            </Table>
          </Card.Body>
        </Card>
      )}

      {data && <Pagination page={data.number} totalPages={data.totalPages} onPageChange={setPage} />}

      {/* Create Doctor Modal */}
      <Modal show={showCreate} onHide={() => setShowCreate(false)} centered>
        <Modal.Header closeButton>
          <Modal.Title>Add New Doctor</Modal.Title>
        </Modal.Header>
        <Form onSubmit={createForm.handleSubmit((v) => createMutation.mutate(v))} noValidate>
          <Modal.Body>
            <ErrorAlert message={actionError} />
            <Form.Group className="mb-2">
              <Form.Label>Full Name</Form.Label>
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
                <Form.Group className="mb-2">
                  <Form.Label>Email</Form.Label>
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
                <Form.Group className="mb-2">
                  <Form.Label>Phone</Form.Label>
                  <Form.Control {...createForm.register('phone')} />
                </Form.Group>
              </Col>
            </Row>
            <Form.Group className="mb-2">
              <Form.Label>Initial Password</Form.Label>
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
                <Form.Group className="mb-2">
                  <Form.Label>Specialization</Form.Label>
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
                <Form.Group className="mb-2">
                  <Form.Label>Qualification</Form.Label>
                  <Form.Control {...createForm.register('qualification')} />
                </Form.Group>
              </Col>
            </Row>
            <Row>
              <Col md={6}>
                <Form.Group className="mb-2">
                  <Form.Label>Experience (years)</Form.Label>
                  <Form.Control
                    type="number"
                    isInvalid={Boolean(createForm.formState.errors.experienceYears)}
                    {...createForm.register('experienceYears')}
                  />
                </Form.Group>
              </Col>
              <Col md={6}>
                <Form.Group className="mb-2">
                  <Form.Label>Consultation Fee (INR)</Form.Label>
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
            <Button variant="secondary" onClick={() => setShowCreate(false)}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" disabled={createMutation.isPending}>
              {createMutation.isPending ? 'Saving...' : 'Create Doctor'}
            </Button>
          </Modal.Footer>
        </Form>
      </Modal>

      {/* Edit Doctor Modal */}
      <Modal show={Boolean(editingDoctor)} onHide={() => setEditingDoctor(null)} centered>
        <Modal.Header closeButton>
          <Modal.Title>Edit Doctor #{editingDoctor?.id}</Modal.Title>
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
            <Form.Group className="mb-2">
              <Form.Label>Full Name</Form.Label>
              <Form.Control
                isInvalid={Boolean(editForm.formState.errors.fullName)}
                {...editForm.register('fullName')}
              />
            </Form.Group>
            <Row>
              <Col md={6}>
                <Form.Group className="mb-2">
                  <Form.Label>Phone</Form.Label>
                  <Form.Control {...editForm.register('phone')} />
                </Form.Group>
              </Col>
              <Col md={6}>
                <Form.Group className="mb-2">
                  <Form.Label>Specialization</Form.Label>
                  <Form.Control
                    isInvalid={Boolean(editForm.formState.errors.specialization)}
                    {...editForm.register('specialization')}
                  />
                </Form.Group>
              </Col>
            </Row>
            <Form.Group className="mb-2">
              <Form.Label>Qualification</Form.Label>
              <Form.Control {...editForm.register('qualification')} />
            </Form.Group>
            <Row>
              <Col md={6}>
                <Form.Group className="mb-2">
                  <Form.Label>Experience (years)</Form.Label>
                  <Form.Control type="number" {...editForm.register('experienceYears')} />
                </Form.Group>
              </Col>
              <Col md={6}>
                <Form.Group className="mb-2">
                  <Form.Label>Consultation Fee (INR)</Form.Label>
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
            <Button variant="secondary" onClick={() => setEditingDoctor(null)}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" disabled={updateMutation.isPending}>
              {updateMutation.isPending ? 'Saving...' : 'Save Changes'}
            </Button>
          </Modal.Footer>
        </Form>
      </Modal>
    </Container>
  );
}
