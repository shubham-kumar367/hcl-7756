import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Badge, Button, Card, Col, Container, Form, InputGroup, Row } from 'react-bootstrap';
import { Link } from 'react-router-dom';
import { doctorApi } from '../../api/doctorApi';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { Pagination } from '../../components/Pagination';
import { useDebounce } from '../../hooks/useDebounce';
import { formatCurrency } from '../../utils/currency';

export function DoctorSearch() {
  const [searchInput, setSearchInput] = useState('');
  const [page, setPage] = useState(0);
  const debouncedSearch = useDebounce(searchInput, 350);

  const { data, isLoading, error } = useQuery({
    queryKey: ['doctors', debouncedSearch, page],
    queryFn: () => doctorApi.searchDoctors({ specialization: debouncedSearch, page, size: 9 }),
  });

  const handleSearchChange = (value: string) => {
    setSearchInput(value);
    setPage(0);
  };

  return (
    <Container className="py-4">
      <Row className="align-items-center mb-4 g-3">
        <Col md={7}>
          <h2 className="fw-bold mb-1">Find a Doctor</h2>
          <p className="text-muted mb-0">
            Browse active clinic specialists and view available appointment slots.
          </p>
        </Col>
        <Col md={5}>
          <InputGroup>
            <Form.Control
              type="search"
              placeholder="Filter by specialization (e.g. Pediatrics)..."
              value={searchInput}
              onChange={(e) => handleSearchChange(e.target.value)}
            />
            {searchInput && (
              <Button variant="outline-secondary" onClick={() => handleSearchChange('')}>
                Clear
              </Button>
            )}
          </InputGroup>
        </Col>
      </Row>

      {error && <ErrorAlert message={extractApiErrorMessage(error, 'Failed to load doctors')} />}

      {isLoading ? (
        <Loader label="Loading doctors..." />
      ) : data && data.content.length === 0 ? (
        <Card className="border-0 shadow-sm text-center py-5">
          <Card.Body>
            <p className="text-muted mb-0">No active doctors matched your search.</p>
          </Card.Body>
        </Card>
      ) : (
        <>
          <Row className="g-4">
            {data?.content.map((doctor) => (
              <Col md={6} lg={4} key={doctor.id}>
                <Card className="h-100 border-0 shadow-sm">
                  <Card.Body className="d-flex flex-column">
                    <div className="d-flex justify-content-between align-items-start mb-2">
                      <div>
                        <h5 className="fw-bold mb-0">{doctor.fullName}</h5>
                        <span className="text-primary small fw-semibold">
                          {doctor.specialization}
                        </span>
                      </div>
                      <Badge bg="success">Active</Badge>
                    </div>

                    <div className="text-muted small mb-3">
                      {doctor.qualification && <div>Qualification: {doctor.qualification}</div>}
                      {doctor.experienceYears !== null && (
                        <div>Experience: {doctor.experienceYears} years</div>
                      )}
                      <div>Consultation Fee: {formatCurrency(doctor.consultationFee)}</div>
                    </div>

                    <div className="mt-auto">
                      <Link
                        to={`/doctors/${doctor.id}/slots`}
                        className="btn btn-outline-primary w-100"
                      >
                        View Available Slots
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
