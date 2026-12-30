import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { ArrowLeft, CalendarX2, Clock, MessageSquare, Stethoscope } from 'lucide-react';
import { Badge, Button, Card, Col, Container, Form, Modal, Row } from 'react-bootstrap';
import { Link, useParams } from 'react-router-dom';
import { doctorApi } from '../../api/doctorApi';
import { feedbackApi } from '../../api/feedbackApi';
import { schedulingApi } from '../../api/schedulingApi';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { DoctorRatingSummaryPanel } from '../../components/DoctorRatingSummaryPanel';
import { EmptyState } from '../../components/EmptyState';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { StarRating } from '../../components/StarRating';
import { Doctor, Slot } from '../../types';
import { formatCurrency } from '../../utils/currency';
import { addDaysIsoDate, formatSlotTime, todayIsoDate } from '../../utils/dateUtils';
import { BookingForm } from './BookingForm';

export function SlotPicker() {
  const { doctorId } = useParams<{ doctorId: string }>();
  const numericDoctorId = Number(doctorId);

  const minDate = todayIsoDate();
  const maxDate = addDaysIsoDate(30);
  const [selectedDate, setSelectedDate] = useState<string>(minDate);
  const [selectedSlot, setSelectedSlot] = useState<Slot | null>(null);
  const [showReviews, setShowReviews] = useState(false);

  const doctorQuery = useQuery({
    queryKey: ['doctor', numericDoctorId],
    queryFn: () => doctorApi.getDoctorById(numericDoctorId),
    enabled: Number.isFinite(numericDoctorId) && numericDoctorId > 0,
  });

  const ratingQuery = useQuery({
    queryKey: ['doctor-rating', numericDoctorId],
    queryFn: () => feedbackApi.getDoctorRating(numericDoctorId),
    enabled: Number.isFinite(numericDoctorId) && numericDoctorId > 0,
  });

  const slotsQuery = useQuery({
    queryKey: ['slots', numericDoctorId, selectedDate],
    queryFn: () => schedulingApi.getSlots(numericDoctorId, selectedDate),
    enabled: Number.isFinite(numericDoctorId) && numericDoctorId > 0 && Boolean(selectedDate),
  });

  const handleDateChange = (nextDate: string) => {
    setSelectedDate(nextDate);
    setSelectedSlot(null);
  };

  if (doctorQuery.isLoading) {
    return (
      <Container fluid="xl" className="py-4 px-3 px-lg-4">
        <Loader variant="cards" rows={2} label="Loading doctor details..." />
      </Container>
    );
  }

  if (doctorQuery.error) {
    return (
      <Container fluid="xl" className="py-4 px-3 px-lg-4">
        <ErrorAlert
          message={extractApiErrorMessage(doctorQuery.error, 'Doctor not found')}
          onRetry={() => doctorQuery.refetch()}
        />
        <Link to="/doctors" className="btn btn-outline-secondary btn-sm">
          Back to Doctors
        </Link>
      </Container>
    );
  }

  const doctor = doctorQuery.data;

  return (
    <Container fluid="xl" className="py-4 px-3 px-lg-4">
      <div className="mb-3">
        <Link
          to="/doctors"
          className="text-decoration-none small d-inline-flex align-items-center gap-1"
        >
          <ArrowLeft size={14} aria-hidden="true" />
          <span>Back to Doctor Search</span>
        </Link>
      </div>

      {doctor && (
        <Card className="mb-4">
          <Card.Body className="p-4 d-flex flex-wrap justify-content-between align-items-center gap-3">
            <div className="d-flex align-items-start gap-3">
              <span className="md-kpi-icon" aria-hidden="true">
                <Stethoscope size={20} />
              </span>
              <div>
                <h1 className="h4 fw-bold mb-1">{doctor.fullName}</h1>
                <div className="text-muted small d-flex flex-wrap align-items-center gap-2">
                  <Badge bg="primary">{doctor.specialization}</Badge>
                  {doctor.qualification && <span>{doctor.qualification}</span>}
                  <span>·</span>
                  <span className="fw-semibold text-body">
                    Fee: {formatCurrency(doctor.consultationFee)}
                  </span>
                </div>
                <div className="d-flex flex-wrap align-items-center gap-2 mt-2">
                  <StarRating
                    value={ratingQuery.data?.averageRating ?? null}
                    count={ratingQuery.data?.ratingCount ?? 0}
                  />
                  <Button
                    variant="link"
                    size="sm"
                    className="p-0 small d-inline-flex align-items-center gap-1"
                    onClick={() => setShowReviews(true)}
                  >
                    <MessageSquare size={13} aria-hidden="true" />
                    <span>View ratings &amp; reviews</span>
                  </Button>
                </div>
              </div>
            </div>
            <Form.Group controlId="slotDatePicker" className="md-slot-date-group">
              <Form.Label className="small fw-semibold mb-1">Appointment Date</Form.Label>
              <Form.Control
                type="date"
                min={minDate}
                max={maxDate}
                value={selectedDate}
                onChange={(e) => handleDateChange(e.target.value)}
              />
            </Form.Group>
          </Card.Body>
        </Card>
      )}

      <Card>
        <Card.Header className="d-flex flex-wrap justify-content-between align-items-center gap-2 py-3 px-4">
          <span className="fw-semibold d-flex align-items-center gap-2">
            <Clock size={16} aria-hidden="true" />
            <span>Slots for {selectedDate}</span>
          </span>
          <div className="d-flex flex-wrap align-items-center gap-3 small text-muted">
            <span className="d-inline-flex align-items-center gap-1">
              <Badge bg="primary">Selected</Badge>
            </span>
            <span className="d-inline-flex align-items-center gap-1">
              <span className="md-status-badge md-status-booked">Available</span>
            </span>
            <span className="d-inline-flex align-items-center gap-1">
              <span className="md-status-badge md-status-cancelled">Unavailable</span>
            </span>
          </div>
        </Card.Header>
        <Card.Body className="p-4">
          {slotsQuery.error && (
            <ErrorAlert
              message={extractApiErrorMessage(slotsQuery.error, 'Failed to load available slots')}
              onRetry={() => slotsQuery.refetch()}
            />
          )}

          {slotsQuery.isLoading ? (
            <Loader variant="table" rows={3} label="Checking available slots..." />
          ) : slotsQuery.data && slotsQuery.data.length === 0 ? (
            <EmptyState
              icon={<CalendarX2 size={24} />}
              title={`No open slots on ${selectedDate}`}
              message="The doctor may be on leave, outside weekly working hours, or all slots may already be booked."
            />
          ) : (
            <Row className="g-2" role="group" aria-label={`Available slots on ${selectedDate}`}>
              {slotsQuery.data?.map((slot) => {
                const isSelected = selectedSlot?.slotStart === slot.slotStart;
                const isAvailable = slot.available;
                return (
                  <Col xs={6} sm={4} md={3} lg={2} key={slot.slotStart}>
                    <Button
                      variant={
                        !isAvailable
                          ? 'outline-secondary'
                          : isSelected
                          ? 'primary'
                          : 'outline-primary'
                      }
                      disabled={!isAvailable}
                      aria-pressed={isSelected}
                      className={`w-100 py-2 md-slot-btn ${
                        !isAvailable ? 'md-slot-btn-unavailable' : ''
                      }`}
                      onClick={() => {
                        if (isAvailable) {
                          setSelectedSlot(slot);
                        }
                      }}
                    >
                      <div className="fw-semibold">{formatSlotTime(slot.slotStart)}</div>
                      <div className="small opacity-75">
                        {isAvailable ? `${slot.durationMinutes} min` : 'Booked'}
                      </div>
                    </Button>
                  </Col>
                );
              })}
            </Row>
          )}

          {selectedSlot && doctor && (
            <BookingForm
              doctor={doctor as Doctor}
              slot={selectedSlot}
              selectedDate={selectedDate}
            />
          )}
        </Card.Body>
      </Card>

      {doctor && (
        <Modal
          show={showReviews}
          onHide={() => setShowReviews(false)}
          size="lg"
          centered
        >
          <Modal.Header closeButton>
            <Modal.Title className="h5 fw-bold">{doctor.fullName} — Ratings &amp; Reviews</Modal.Title>
          </Modal.Header>
          <Modal.Body className="p-4">
            <DoctorRatingSummaryPanel doctorId={doctor.id} />
          </Modal.Body>
        </Modal>
      )}
    </Container>
  );
}
