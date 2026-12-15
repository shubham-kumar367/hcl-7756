import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Award, CalendarPlus, Search, Stethoscope, X } from 'lucide-react';
import { Badge, Button, Card, Col, Container, Form, InputGroup, Row } from 'react-bootstrap';
import { Link } from 'react-router-dom';
import { doctorApi } from '../../api/doctorApi';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { EmptyState } from '../../components/EmptyState';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { Pagination } from '../../components/Pagination';
import { useDebounce } from '../../hooks/useDebounce';
import { formatCurrency } from '../../utils/currency';

export function DoctorSearch() {
  const [searchInput, setSearchInput] = useState('');
  const [page, setPage] = useState(0);
  const debouncedSearch = useDebounce(searchInput, 350);

  const { data, isLoading, error, refetch } = useQuery({
    queryKey: ['doctors', debouncedSearch, page],
    queryFn: () => doctorApi.searchDoctors({ specialization: debouncedSearch, page, size: 9 }),
  });

  const handleSearchChange = (value: string) => {
    setSearchInput(value);
    setPage(0);
  };

  return (
    <Container fluid="xl" className="py-4 px-3 px-lg-4">
      <div className="md-page-header">
        <div>
          <h1 className="h3 fw-bold mb-1">Find a Doctor</h1>
          <p className="text-muted small mb-0">
            Browse active clinic specialists and pick an open consultation slot.
          </p>
        </div>
        <div className="md-search-box">
          <Form.Label htmlFor="doctorSearchInput" className="visually-hidden">
            Filter doctors by specialization
          </Form.Label>
          <InputGroup>
            <InputGroup.Text aria-hidden="true">
              <Search size={16} />
            </InputGroup.Text>
            <Form.Control
              id="doctorSearchInput"
              type="search"
              placeholder="Filter by specialization (e.g. Pediatrics)..."
              value={searchInput}
              onChange={(e) => handleSearchChange(e.target.value)}
            />
            {searchInput && (
              <Button
                variant="outline-secondary"
                onClick={() => handleSearchChange('')}
                aria-label="Clear search filter"
              >
                <X size={15} aria-hidden="true" />
              </Button>
            )}
          </InputGroup>
        </div>
      </div>

      {error && (
        <ErrorAlert
          message={extractApiErrorMessage(error, 'Failed to load doctors')}
          onRetry={() => refetch()}
        />
      )}

      {isLoading ? (
        <Loader variant="cards" rows={6} label="Loading doctors..." />
      ) : data && data.content.length === 0 ? (
        <Card>
          <EmptyState
            icon={<Stethoscope size={24} />}
            title="No doctors matched your filter"
            message="Try another specialization keyword or clear the search filter."
            action={
              searchInput ? (
                <Button variant="outline-primary" size="sm" onClick={() => handleSearchChange('')}>
                  Clear Search
                </Button>
              ) : undefined
            }
          />
        </Card>
      ) : (
        <>
          <Row className="g-4">
            {data?.content.map((doctor) => (
              <Col md={6} lg={4} key={doctor.id}>
                <Card className="h-100">
                  <Card.Body className="d-flex flex-column p-4">
                    <div className="d-flex justify-content-between align-items-start gap-2 mb-3">
                      <div className="d-flex align-items-start gap-3">
                        <span className="md-kpi-icon" aria-hidden="true">
                          <Stethoscope size={18} />
                        </span>
                        <div>
                          <h2 className="h6 fw-bold mb-1">{doctor.fullName}</h2>
                          <Badge bg="primary" className="fw-medium">
                            {doctor.specialization}
                          </Badge>
                        </div>
                      </div>
                      <span className="md-status-badge md-status-completed">Active</span>
                    </div>

                    <div className="text-muted small d-flex flex-column gap-1 mb-4">
                      {doctor.qualification && (
                        <div className="d-flex align-items-center gap-2">
                          <Award size={14} aria-hidden="true" />
                          <span>{doctor.qualification}</span>
                        </div>
                      )}
                      {doctor.experienceYears !== null && (
                        <div>Experience: {doctor.experienceYears} years</div>
                      )}
                      <div className="fw-semibold text-body mt-1">
                        Consultation Fee: {formatCurrency(doctor.consultationFee)}
                      </div>
                    </div>

                    <div className="mt-auto">
                      <Link
                        to={`/doctors/${doctor.id}/slots`}
                        className="btn btn-primary w-100 d-inline-flex align-items-center justify-content-center gap-2"
                      >
                        <CalendarPlus size={16} aria-hidden="true" />
                        <span>View Available Slots</span>
                      </Link>
                    </div>
                  </Card.Body>
                </Card>
              </Col>
            ))}
          </Row>

          {data && (
            <Pagination page={data.number} totalPages={data.totalPages} onPageChange={setPage} />
          )}
        </>
      )}
    </Container>
  );
}
