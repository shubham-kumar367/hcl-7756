import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Plus, Search, Users } from 'lucide-react';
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
import { z } from 'zod';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { receptionistApi } from '../../api/receptionistApi';
import { EmptyState } from '../../components/EmptyState';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { Pagination } from '../../components/Pagination';
import { useToast } from '../../components/ToastContext';
import { useDebounce } from '../../hooks/useDebounce';
import { Receptionist } from '../../types';

const createReceptionistSchema = z.object({
  fullName: z.string().min(2, 'Full name is required').max(100),
  email: z.string().email('Valid email is required').max(120),
  password: z.string().min(8, 'Password must be at least 8 characters').max(72),
  phone: z.string().max(20).optional(),
});

const editReceptionistSchema = z.object({
  fullName: z.string().min(2, 'Full name is required').max(100),
  phone: z.string().max(20).optional(),
  active: z.boolean(),
});

type CreateReceptionistForm = z.infer<typeof createReceptionistSchema>;
type EditReceptionistForm = z.infer<typeof editReceptionistSchema>;

export function ReceptionistManagement() {
  const queryClient = useQueryClient();
  const { showToast } = useToast();
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const debouncedSearch = useDebounce(search, 350);

  const [showCreate, setShowCreate] = useState(false);
  const [editing, setEditing] = useState<Receptionist | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const { data, isLoading, error, refetch } = useQuery({
    queryKey: ['admin-receptionists', debouncedSearch, page],
    queryFn: () =>
      receptionistApi.listReceptionists({ query: debouncedSearch, page, size: 10 }),
  });

  const createForm = useForm<CreateReceptionistForm>({
    resolver: zodResolver(createReceptionistSchema),
  });

  const editForm = useForm<EditReceptionistForm>({
    resolver: zodResolver(editReceptionistSchema),
  });

  const createMutation = useMutation({
    mutationFn: receptionistApi.createReceptionist,
    onSuccess: (created) => {
      queryClient.invalidateQueries({ queryKey: ['admin-receptionists'] });
      createForm.reset({ fullName: '', email: '', password: '', phone: '' });
      setShowCreate(false);
      setActionError(null);
      showToast(`Added receptionist ${created.fullName}.`, 'success');
    },
    onError: (err) => setActionError(extractApiErrorMessage(err, 'Failed to create receptionist')),
  });

  const updateMutation = useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: EditReceptionistForm }) =>
      receptionistApi.updateReceptionist(id, payload),
    onSuccess: (updated) => {
      queryClient.invalidateQueries({ queryKey: ['admin-receptionists'] });
      setEditing(null);
      setActionError(null);
      showToast(`Updated ${updated.fullName}.`, 'success');
    },
    onError: (err) => setActionError(extractApiErrorMessage(err, 'Failed to update receptionist')),
  });

  const openEditModal = (rec: Receptionist) => {
    setActionError(null);
    setEditing(rec);
    editForm.reset({
      fullName: rec.fullName,
      phone: rec.phone ?? '',
      active: rec.active,
    });
  };

  return (
    <Container fluid="xl" className="py-4 px-3 px-lg-4">
      <div className="md-page-header">
        <div>
          <h1 className="h3 fw-bold mb-1">Receptionist Management</h1>
          <p className="text-muted small mb-0">
            Create front-desk receptionist accounts and manage active status.
          </p>
        </div>
        <div className="d-flex flex-wrap gap-2 align-items-center">
          <Form.Label htmlFor="adminReceptionistFilter" className="visually-hidden">
            Search receptionists by name or email
          </Form.Label>
          <InputGroup size="sm" className="md-search-box">
            <InputGroup.Text aria-hidden="true">
              <Search size={15} />
            </InputGroup.Text>
            <Form.Control
              id="adminReceptionistFilter"
              type="search"
              placeholder="Search name or email..."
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
            <span>Add Receptionist</span>
          </Button>
        </div>
      </div>

      {error && (
        <ErrorAlert
          message={extractApiErrorMessage(error, 'Failed to load receptionists')}
          onRetry={() => refetch()}
        />
      )}

      {isLoading ? (
        <Card>
          <Loader variant="table" rows={4} label="Loading receptionists..." />
        </Card>
      ) : (
        <Card>
          <Card.Body className="p-0">
            <div className="md-table-wrap">
              <Table hover className="md-table align-middle">
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>Receptionist</th>
                    <th>Phone</th>
                    <th>Status</th>
                    <th>Created</th>
                    <th className="text-end">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {data?.content.map((rec) => (
                    <tr key={rec.id}>
                      <td>{rec.id}</td>
                      <td>
                        <div className="fw-semibold">{rec.fullName}</div>
                        <div className="small text-muted">{rec.email}</div>
                      </td>
                      <td>{rec.phone || '—'}</td>
                      <td>
                        <span
                          className={`md-status-badge ${
                            rec.active ? 'md-status-completed' : 'md-status-cancelled'
                          }`}
                        >
                          {rec.active ? 'Active' : 'Inactive'}
                        </span>
                      </td>
                      <td className="small text-muted">
                        {rec.createdAt ? rec.createdAt.replace('T', ' ').slice(0, 16) : '—'}
                      </td>
                      <td className="text-end">
                        <Button
                          size="sm"
                          variant="outline-primary"
                          onClick={() => openEditModal(rec)}
                        >
                          Edit
                        </Button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </Table>
            </div>
            {data?.content.length === 0 && (
              <EmptyState
                icon={<Users size={24} />}
                title="No receptionists found"
                message="Try clearing the search filter or add a new front-desk receptionist."
                action={
                  <Button
                    variant="primary"
                    size="sm"
                    onClick={() => {
                      setActionError(null);
                      setShowCreate(true);
                    }}
                  >
                    Add Receptionist
                  </Button>
                }
              />
            )}
          </Card.Body>
        </Card>
      )}

      {data && <Pagination page={data.number} totalPages={data.totalPages} onPageChange={setPage} />}

      <Modal show={showCreate} onHide={() => setShowCreate(false)} centered>
        <Modal.Header closeButton>
          <Modal.Title className="h5 fw-bold">Add New Receptionist</Modal.Title>
        </Modal.Header>
        <Form
          onSubmit={createForm.handleSubmit((vals) => createMutation.mutate(vals))}
          noValidate
        >
          <Modal.Body className="p-4">
            <ErrorAlert message={actionError} />
            <Row className="g-3">
              <Col md={6}>
                <Form.Group controlId="recCreateFullName">
                  <Form.Label className="small fw-semibold">Full Name</Form.Label>
                  <Form.Control
                    isInvalid={Boolean(createForm.formState.errors.fullName)}
                    placeholder="Kavita Rao"
                    {...createForm.register('fullName')}
                  />
                  <Form.Control.Feedback type="invalid">
                    {createForm.formState.errors.fullName?.message}
                  </Form.Control.Feedback>
                </Form.Group>
              </Col>
              <Col md={6}>
                <Form.Group controlId="recCreateEmail">
                  <Form.Label className="small fw-semibold">Email</Form.Label>
                  <Form.Control
                    type="email"
                    isInvalid={Boolean(createForm.formState.errors.email)}
                    placeholder="kavita@medidesk.local"
                    {...createForm.register('email')}
                  />
                  <Form.Control.Feedback type="invalid">
                    {createForm.formState.errors.email?.message}
                  </Form.Control.Feedback>
                </Form.Group>
              </Col>
              <Col md={6}>
                <Form.Group controlId="recCreatePassword">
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
              </Col>
              <Col md={6}>
                <Form.Group controlId="recCreatePhone">
                  <Form.Label className="small fw-semibold">Phone (optional)</Form.Label>
                  <Form.Control placeholder="9800000010" {...createForm.register('phone')} />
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
              {createMutation.isPending && (
                <Spinner animation="border" size="sm" aria-hidden="true" />
              )}
              <span>{createMutation.isPending ? 'Creating...' : 'Create Receptionist'}</span>
            </Button>
          </Modal.Footer>
        </Form>
      </Modal>

      <Modal show={Boolean(editing)} onHide={() => setEditing(null)} centered>
        <Modal.Header closeButton>
          <Modal.Title className="h5 fw-bold">
            Edit Receptionist — {editing?.fullName}
          </Modal.Title>
        </Modal.Header>
        <Form
          onSubmit={editForm.handleSubmit((vals) => {
            if (editing) {
              updateMutation.mutate({ id: editing.id, payload: vals });
            }
          })}
          noValidate
        >
          <Modal.Body className="p-4">
            <ErrorAlert message={actionError} />
            <Row className="g-3">
              <Col md={6}>
                <Form.Group controlId="recEditFullName">
                  <Form.Label className="small fw-semibold">Full Name</Form.Label>
                  <Form.Control
                    isInvalid={Boolean(editForm.formState.errors.fullName)}
                    {...editForm.register('fullName')}
                  />
                  <Form.Control.Feedback type="invalid">
                    {editForm.formState.errors.fullName?.message}
                  </Form.Control.Feedback>
                </Form.Group>
              </Col>
              <Col md={6}>
                <Form.Group controlId="recEditPhone">
                  <Form.Label className="small fw-semibold">Phone</Form.Label>
                  <Form.Control {...editForm.register('phone')} />
                </Form.Group>
              </Col>
              <Col xs={12}>
                <Form.Check
                  type="switch"
                  id="recActiveSwitch"
                  label="Account is active"
                  {...editForm.register('active')}
                />
              </Col>
            </Row>
          </Modal.Body>
          <Modal.Footer>
            <Button variant="outline-secondary" onClick={() => setEditing(null)}>
              Cancel
            </Button>
            <Button
              type="submit"
              variant="primary"
              disabled={updateMutation.isPending}
              className="d-inline-flex align-items-center gap-2"
            >
              {updateMutation.isPending && (
                <Spinner animation="border" size="sm" aria-hidden="true" />
              )}
              <span>{updateMutation.isPending ? 'Saving...' : 'Save Changes'}</span>
            </Button>
          </Modal.Footer>
        </Form>
      </Modal>
    </Container>
  );
}
