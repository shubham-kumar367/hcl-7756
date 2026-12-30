import { useMemo, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Award, CalendarPlus, MessageSquare, Search, Stethoscope, X } from 'lucide-react';
import { Badge, Button, Card, Col, Container, Form, InputGroup, Modal, Row } from 'react-bootstrap';
import { Link } from 'react-router-dom';
import { doctorApi } from '../../api/doctorApi';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { feedbackApi } from '../../api/feedbackApi';
import { DoctorRatingSummaryPanel } from '../../components/DoctorRatingSummaryPanel';
import { EmptyState } from '../../components/EmptyState';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { Pagination } from '../../components/Pagination';
import { StarRating } from '../../components/StarRating';
import { useDebounce } from '../../hooks/useDebounce';
import { Doctor, DoctorRating } from '../../types';
import { formatCurrency } from '../../utils/currency';

export function DoctorSearch() {
  const [searchInput, setSearchInput] = useState('');
  const [minRating, setMinRating] = useState<string>('0');
  const [sortByRating, setSortByRating] = useState<'default' | 'highest'>('default');
  const [reviewsDoctor, setReviewsDoctor] = useState<Doctor | null>(null);
  const [page, setPage] = useState(0);
  const debouncedSearch = useDebounce(searchInput, 350);

  const { data, isLoading, error, refetch } = useQuery({
    queryKey: ['doctors', debouncedSearch, page],
    queryFn: () => doctorApi.searchDoctors({ specialization: debouncedSearch, page, size: 9 }),
  });

  const doctorIds = useMemo(
    () => (data?.content ?? []).map((d) => d.id),
    [data?.content]
  );

  const ratingsQuery = useQuery({
    queryKey: ['doctor-ratings-bulk', doctorIds],
    queryFn: () => feedbackApi.getDoctorRatingsBulk(doctorIds),
    enabled: doctorIds.length > 0,
  });

  const ratingsByDoctor = useMemo(() => {
    const map = new Map<number, DoctorRating>();
    (ratingsQuery.data ?? []).forEach((r) => map.set(r.doctorId, r));
    return map;
  }, [ratingsQuery.data]);

  const filteredDoctors = useMemo(() => {
    const base = data?.content ?? [];
    const minVal = Number(minRating);
    const filtered = minVal > 0
      ? base.filter((doc) => {
          const avg = ratingsByDoctor.get(doc.id)?.averageRating ?? null;
          return avg !== null && avg >= minVal;
        })
      : base;

    if (sortByRating === 'highest') {
      return [...filtered].sort((a, b) => {
        const ra = ratingsByDoctor.get(a.id)?.averageRating ?? -1;
        const rb = ratingsByDoctor.get(b.id)?.averageRating ?? -1;
        if (rb !== ra) return rb - ra;
        return (ratingsByDoctor.get(b.id)?.ratingCount ?? 0) - (ratingsByDoctor.get(a.id)?.ratingCount ?? 0);
      });
    }
    return filtered;
  }, [data?.content, minRating, sortByRating, ratingsByDoctor]);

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
            Browse active clinic specialists, compare patient ratings, and pick an open slot.
          </p>
        </div>
        <div className="d-flex flex-wrap gap-2 align-items-center">
          <div className="md-search-box" style={{ maxWidth: '17rem' }}>
            <Form.Label htmlFor="doctorSearchInput" className="visually-hidden">
              Filter doctors by specialization
            </Form.Label>
            <InputGroup size="sm">
              <InputGroup.Text aria-hidden="true">
                <Search size={15} />
              </InputGroup.Text>
              <Form.Control
                id="doctorSearchInput"
                type="search"
                placeholder="Filter specialization..."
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
          <Form.Select
            size="sm"
            aria-label="Minimum rating"
            value={minRating}
            onChange={(e) => setMinRating(e.target.value)}
            style={{ width: 'auto', minWidth: '145px' }}
          >
            <option value="0">All ratings</option>
            <option value="4">4.0+ stars</option>
            <option value="3">3.0+ stars</option>
          </Form.Select>
          <Form.Select
            size="sm"
            aria-label="Sort by rating"
            value={sortByRating}
            onChange={(e) => setSortByRating(e.target.value as 'default' | 'highest')}
            style={{ width: 'auto', minWidth: '150px' }}
          >
            <option value="default">Sort: Default</option>
            <option value="highest">Sort by rating</option>
          </Form.Select>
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
      ) : filteredDoctors.length === 0 ? (
        <Card>
          <EmptyState
            icon={<Stethoscope size={24} />}
            title="No doctors matched your filter"
            message="Try another specialization keyword, lower the minimum rating, or clear filters."
            action={
              searchInput || minRating !== '0' ? (
                <Button
                  variant="outline-primary"
                  size="sm"
                  onClick={() => {
                    handleSearchChange('');
                    setMinRating('0');
                  }}
                >
                  Clear Filters
                </Button>
              ) : undefined
            }
          />
        </Card>
      ) : (
        <>
          <Row className="g-4">
            {filteredDoctors.map((doctor) => {
              const rating = ratingsByDoctor.get(doctor.id);
              return (
                <Col md={6} lg={4} key={doctor.id}>
                  <Card className="h-100">
                    <Card.Body className="d-flex flex-column p-4">
                      <div className="d-flex justify-content-between align-items-start gap-2 mb-2">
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

                      <div className="mb-3">
                        <StarRating
                          value={rating?.averageRating ?? null}
                          count={rating?.ratingCount ?? 0}
                        />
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

                      <div className="mt-auto d-flex flex-column gap-2">
                        <Link
                          to={`/doctors/${doctor.id}/slots`}
                          className="btn btn-primary w-100 d-inline-flex align-items-center justify-content-center gap-2"
                        >
                          <CalendarPlus size={16} aria-hidden="true" />
                          <span>View Available Slots</span>
                        </Link>
                        <Button
                          variant="outline-secondary"
                          size="sm"
                          className="w-100 d-inline-flex align-items-center justify-content-center gap-2"
                          onClick={() => setReviewsDoctor(doctor)}
                        >
                          <MessageSquare size={14} aria-hidden="true" />
                          <span>Rating &amp; Reviews</span>
                        </Button>
                      </div>
                    </Card.Body>
                  </Card>
                </Col>
              );
            })}
          </Row>

          {data && (
            <Pagination page={data.number} totalPages={data.totalPages} onPageChange={setPage} />
          )}
        </>
      )}

      <Modal
        show={reviewsDoctor !== null}
        onHide={() => setReviewsDoctor(null)}
        size="lg"
        centered
      >
        <Modal.Header closeButton>
          <Modal.Title className="h5 fw-bold">
            {reviewsDoctor?.fullName} — Patient Ratings
          </Modal.Title>
        </Modal.Header>
        <Modal.Body className="p-4">
          {reviewsDoctor && <DoctorRatingSummaryPanel doctorId={reviewsDoctor.id} />}
        </Modal.Body>
      </Modal>
    </Container>
  );
}
