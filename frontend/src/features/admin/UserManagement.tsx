import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Search, ShieldCheck, UserCheck, UserX } from 'lucide-react';
import { Button, Card, Container, Form, InputGroup, Table } from 'react-bootstrap';
import { adminUserApi } from '../../api/adminUserApi';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { useAuth } from '../../auth/useAuth';
import { ConfirmModal } from '../../components/ConfirmModal';
import { EmptyState } from '../../components/EmptyState';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { Pagination } from '../../components/Pagination';
import { useToast } from '../../components/ToastContext';
import { useDebounce } from '../../hooks/useDebounce';
import { Role, UserProfile } from '../../types';
import { formatCurrency } from '../../utils/currency';

type StatusFilter = 'ALL' | 'ACTIVE' | 'INACTIVE';

export function UserManagement() {
  const { user: currentUser } = useAuth();
  const queryClient = useQueryClient();
  const { showToast } = useToast();

  const [search, setSearch] = useState('');
  const [roleFilter, setRoleFilter] = useState<Role | ''>('');
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('ALL');
  const [page, setPage] = useState(0);
  const debouncedSearch = useDebounce(search, 350);

  const [pendingToggle, setPendingToggle] = useState<{
    target: UserProfile;
    nextActive: boolean;
  } | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const activeParam =
    statusFilter === 'ACTIVE' ? true : statusFilter === 'INACTIVE' ? false : undefined;

  const { data, isLoading, error, refetch } = useQuery({
    queryKey: ['admin-users', roleFilter, statusFilter, debouncedSearch, page],
    queryFn: () =>
      adminUserApi.listUsers({
        role: roleFilter || undefined,
        active: activeParam,
        query: debouncedSearch,
        page,
        size: 10,
      }),
  });

  const statusMutation = useMutation({
    mutationFn: ({ id, active }: { id: number; active: boolean }) =>
      adminUserApi.updateUserStatus(id, active),
    onSuccess: (updated) => {
      queryClient.invalidateQueries({ queryKey: ['admin-users'] });
      queryClient.invalidateQueries({ queryKey: ['admin-doctors'] });
      queryClient.invalidateQueries({ queryKey: ['admin-receptionists'] });
      queryClient.invalidateQueries({ queryKey: ['patients'] });
      setPendingToggle(null);
      setActionError(null);
      showToast(
        `${updated.active ? 'Activated' : 'Deactivated'} ${updated.fullName}.`,
        'success'
      );
    },
    onError: (err) => {
      setPendingToggle(null);
      setActionError(extractApiErrorMessage(err, 'Failed to update user status'));
    },
  });

  const renderDetails = (item: UserProfile) => {
    if (item.patientProfile) {
      const p = item.patientProfile;
      return (
        <div className="small">
          <div>
            DOB {p.dateOfBirth} • {p.gender}
          </div>
          {p.emergencyContact && (
            <div className="text-muted">Emergency: {p.emergencyContact}</div>
          )}
        </div>
      );
    }
    if (item.doctorProfile) {
      const d = item.doctorProfile;
      return (
        <div className="small">
          <div>{d.specialization}</div>
          <div className="text-muted">{formatCurrency(d.consultationFee)}</div>
        </div>
      );
    }
    return <span className="text-muted">—</span>;
  };

  return (
    <Container fluid="xl" className="py-4 px-3 px-lg-4">
      <div className="md-page-header">
        <div>
          <h1 className="h3 fw-bold mb-1">User &amp; Patient Management</h1>
          <p className="text-muted small mb-0">
            Browse all clinic accounts, filter patients or staff, and activate or deactivate access.
          </p>
        </div>

        <div className="d-flex flex-wrap gap-2 align-items-center">
          <Form.Label htmlFor="adminUserSearch" className="visually-hidden">
            Search users by name or email
          </Form.Label>
          <InputGroup size="sm" className="md-search-box">
            <InputGroup.Text aria-hidden="true">
              <Search size={15} />
            </InputGroup.Text>
            <Form.Control
              id="adminUserSearch"
              type="search"
              placeholder="Search name or email..."
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
            />
          </InputGroup>

          <Form.Select
            size="sm"
            aria-label="Filter by role"
            value={roleFilter}
            onChange={(e) => {
              setRoleFilter(e.target.value as Role | '');
              setPage(0);
            }}
            style={{ width: 'auto', minWidth: '140px' }}
          >
            <option value="">All Roles</option>
            <option value="PATIENT">Patients</option>
            <option value="DOCTOR">Doctors</option>
            <option value="RECEPTIONIST">Receptionists</option>
            <option value="ADMIN">Admins</option>
          </Form.Select>

          <Form.Select
            size="sm"
            aria-label="Filter by status"
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value as StatusFilter);
              setPage(0);
            }}
            style={{ width: 'auto', minWidth: '130px' }}
          >
            <option value="ALL">All Statuses</option>
            <option value="ACTIVE">Active</option>
            <option value="INACTIVE">Inactive</option>
          </Form.Select>
        </div>
      </div>

      {actionError && <ErrorAlert message={actionError} />}

      {error && (
        <ErrorAlert
          message={extractApiErrorMessage(error, 'Failed to load clinic users')}
          onRetry={() => refetch()}
        />
      )}

      {isLoading ? (
        <Card>
          <Loader variant="table" rows={5} label="Loading users..." />
        </Card>
      ) : (
        <Card>
          <Card.Body className="p-0">
            <div className="md-table-wrap">
              <Table hover className="md-table align-middle">
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>User</th>
                    <th>Role</th>
                    <th>Phone</th>
                    <th>Profile Details</th>
                    <th>Status</th>
                    <th>Created</th>
                    <th className="text-end">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {data?.content.map((item) => {
                    const isSelf = currentUser?.id === item.id;
                    return (
                      <tr key={item.id}>
                        <td>{item.id}</td>
                        <td>
                          <div className="fw-semibold">{item.fullName}</div>
                          <div className="small text-muted">{item.email}</div>
                        </td>
                        <td>
                          <span className="md-role-badge">{item.role}</span>
                        </td>
                        <td>{item.phone || '—'}</td>
                        <td>{renderDetails(item)}</td>
                        <td>
                          <span
                            className={`md-status-badge ${
                              item.active ? 'md-status-completed' : 'md-status-cancelled'
                            }`}
                          >
                            {item.active ? 'Active' : 'Inactive'}
                          </span>
                        </td>
                        <td className="small text-muted">
                          {item.createdAt ? item.createdAt.replace('T', ' ').slice(0, 16) : '—'}
                        </td>
                        <td className="text-end">
                          {item.active ? (
                            <Button
                              size="sm"
                              variant="outline-danger"
                              disabled={isSelf || statusMutation.isPending}
                              title={isSelf ? 'You cannot deactivate your own account' : undefined}
                              className="d-inline-flex align-items-center gap-1"
                              onClick={() => {
                                setActionError(null);
                                setPendingToggle({ target: item, nextActive: false });
                              }}
                            >
                              <UserX size={14} aria-hidden="true" />
                              <span>{isSelf ? 'Current User' : 'Deactivate'}</span>
                            </Button>
                          ) : (
                            <Button
                              size="sm"
                              variant="outline-success"
                              disabled={statusMutation.isPending}
                              className="d-inline-flex align-items-center gap-1"
                              onClick={() => {
                                setActionError(null);
                                setPendingToggle({ target: item, nextActive: true });
                              }}
                            >
                              <UserCheck size={14} aria-hidden="true" />
                              <span>Activate</span>
                            </Button>
                          )}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </Table>
            </div>

            {data?.content.length === 0 && (
              <EmptyState
                icon={<ShieldCheck size={24} />}
                title="No matching users found"
                message="Try clearing your search query or switching the role and status filters."
                action={
                  (search || roleFilter || statusFilter !== 'ALL') ? (
                    <Button
                      variant="outline-secondary"
                      size="sm"
                      onClick={() => {
                        setSearch('');
                        setRoleFilter('');
                        setStatusFilter('ALL');
                        setPage(0);
                      }}
                    >
                      Reset Filters
                    </Button>
                  ) : undefined
                }
              />
            )}
          </Card.Body>
        </Card>
      )}

      {data && <Pagination page={data.number} totalPages={data.totalPages} onPageChange={setPage} />}

      <ConfirmModal
        show={pendingToggle !== null}
        title={pendingToggle?.nextActive ? 'Activate User Account' : 'Deactivate User Account'}
        message={
          pendingToggle?.nextActive
            ? `Reactivate ${pendingToggle.target.fullName} (${pendingToggle.target.email}) so they can sign in again?`
            : `Deactivate ${pendingToggle?.target.fullName ?? ''} (${pendingToggle?.target.email ?? ''})? They will be blocked from signing in until reactivated.`
        }
        confirmLabel={pendingToggle?.nextActive ? 'Activate' : 'Deactivate'}
        confirmVariant={pendingToggle?.nextActive ? 'success' : 'danger'}
        isSubmitting={statusMutation.isPending}
        onConfirm={() => {
          if (pendingToggle) {
            statusMutation.mutate({
              id: pendingToggle.target.id,
              active: pendingToggle.nextActive,
            });
          }
        }}
        onCancel={() => {
          if (!statusMutation.isPending) {
            setPendingToggle(null);
          }
        }}
      />
    </Container>
  );
}
