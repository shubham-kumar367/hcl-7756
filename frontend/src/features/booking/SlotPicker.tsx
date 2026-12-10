import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Alert, Badge, Button, Card, Col, Container, Form, Row } from 'react-bootstrap';
import { Link, useParams } from 'react-router-dom';
import { doctorApi } from '../../api/doctorApi';
import { schedulingApi } from '../../api/schedulingApi';
import { extractApiErrorMessage } from '../../api/axiosClient';
import { ErrorAlert } from '../../components/ErrorAlert';
import { Loader } from '../../components/Loader';
import { Slot } from '../../types';
import { formatCurrency } from '../../utils/currency';
import { addDaysIsoDate, formatSlotTime, todayIsoDate } from '../../utils/dateUtils';

export function SlotPicker() {
  const { doctorId } = useParams<{ doctorId: string }>();
  const numericDoctorId = Number(doctorId);

  const minDate = todayIsoDate();
  const maxDate = addDaysIsoDate(30);
  const [selectedDate, setSelectedDate] = useState<string>(minDate);
  const [selectedSlot, setSelectedSlot] = useState<Slot | null>(null);

  const doctorQuery = useQuery({
    queryKey: ['doctor', numericDoctorId],
    queryFn: () => doctorApi.getDoctorById(numericDoctorId),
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
    return <Loader label="Loading doctor details..." />;
  }

  if (doctorQuery.error) {
    return (
      <Container className="py-4">
        <ErrorAlert message={extractApiErrorMessage(doctorQuery.error, 'Doctor not found')} />
        <Link to="/doctors" className="btn btn-outline-secondary">
          Back to Doctors
        </Link>
      </Container>
    );
  }

  const doctor = doctorQuery.data;

  return (
    <Container className="py-4">
      <div className="mb-3">
        <Link to="/doctors" className="text-decoration-none small">
          &larr; Back to Doctor Search
        </Link>
      </div>

      {doctor && (
        <Card className="border-0 shadow-sm mb-4">
          <Card.Body className="d-flex flex-wrap justify-content-between align-items-center gap-3">
            <div>
              <h3 className="fw-bold mb-1">{doctor.fullName}</h3>
              <div className="text-muted">
                <Badge bg="primary" className="me-2">
                  {doctor.specialization}
                </Badge>
                {doctor.qualification && <span className="me-3">{doctor.qualification}</span>}
                <span>Fee: {formatCurrency(doctor.consultationFee)}</span>
              </div>
            </div>
            <Form.Group controlId="slotDatePicker" style={{ minWidth: 220 }}>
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

      <Card className="border-0 shadow-sm">
        <Card.Header className="bg-white fw-semibold">
          Available Slots for {selectedDate}
        </Card.Header>
        <Card.Body>
          {slotsQuery.error && (
            <ErrorAlert
              message={extractApiErrorMessage(slotsQuery.error, 'Failed to load available slots')}
            />
          )}

          {slotsQuery.isLoading ? (
            <Loader label="Checking available slots..." />
          ) : slotsQuery.data && slotsQuery.data.length === 0 ? (
            <Alert variant="secondary" className="mb-0">
              No free slots available on {selectedDate}. The doctor may be on leave, outside
              working hours, or all slots may have passed/been booked.
            </Alert>
          ) : (
            <Row className="g-2">
              {slotsQuery.data?.map((slot) => {
                const isSelected = selectedSlot?.slotStart === slot.slotStart;
                return (
                  <Col xs={6} sm={4} md={3} lg={2} key={slot.slotStart}>
                    <Button
                      variant={isSelected ? 'primary' : 'outline-primary'}
                      className="w-100 py-2"
                      onClick={() => setSelectedSlot(slot)}
                    >
                      <div className="fw-semibold">{formatSlotTime(slot.slotStart)}</div>
                      <div className="small opacity-75">{slot.durationMinutes} min</div>
                    </Button>
                  </Col>
                );
              })}
            </Row>
          )}

          {selectedSlot && (
            <Alert variant="info" className="mt-4 mb-0 d-flex justify-content-between align-items-center flex-wrap gap-2">
              <div>
                <strong>Selected Slot:</strong> {selectedDate} at{' '}
                {formatSlotTime(selectedSlot.slotStart)} – {formatSlotTime(selectedSlot.slotEnd)}
              </div>
              <span className="small text-muted">
                Appointment booking action will be enabled in Phase 3.
              </span>
            </Alert>
          )}
        </Card.Body>
      </Card>
    </Container>
  );
}
