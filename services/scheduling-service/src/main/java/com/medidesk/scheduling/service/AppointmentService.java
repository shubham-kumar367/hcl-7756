package com.medidesk.scheduling.service;

import com.medidesk.common.enums.Role;
import com.medidesk.common.event.AppointmentEvent;
import com.medidesk.common.event.RabbitConstants;
import com.medidesk.scheduling.client.AuthDoctorGateway;
import com.medidesk.scheduling.client.AuthDoctorResponse;
import com.medidesk.scheduling.client.AuthPatientResponse;
import com.medidesk.scheduling.dto.request.BookAppointmentRequest;
import com.medidesk.scheduling.dto.request.ChangeStatusRequest;
import com.medidesk.scheduling.dto.request.RescheduleAppointmentRequest;
import com.medidesk.scheduling.dto.response.AppointmentResponse;
import com.medidesk.scheduling.dto.response.StatusHistoryResponse;
import com.medidesk.scheduling.entity.Appointment;
import com.medidesk.scheduling.entity.AppointmentStatusHistory;
import com.medidesk.scheduling.entity.DoctorAvailability;
import com.medidesk.scheduling.entity.Feedback;
import com.medidesk.scheduling.enums.AppointmentStatus;
import com.medidesk.scheduling.exception.BusinessValidationException;
import com.medidesk.scheduling.exception.ResourceNotFoundException;
import com.medidesk.scheduling.exception.SlotAlreadyBookedException;
import com.medidesk.scheduling.messaging.AppointmentDomainEvent;
import com.medidesk.scheduling.repository.AppointmentRepository;
import com.medidesk.scheduling.repository.AvailabilityRepository;
import com.medidesk.scheduling.repository.FeedbackRepository;
import com.medidesk.scheduling.repository.LeaveRepository;
import com.medidesk.scheduling.repository.StatusHistoryRepository;
import com.medidesk.scheduling.security.AuthenticatedUser;
import com.medidesk.scheduling.util.AppointmentNumberGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final AvailabilityRepository availabilityRepository;
    private final LeaveRepository leaveRepository;
    private final FeedbackRepository feedbackRepository;
    private final AppointmentStatusPolicy statusPolicy;
    private final AuthDoctorGateway authDoctorGateway;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;
    private final int bookingWindowDays;
    private final int feedbackSubmitWindowDays;

    public AppointmentService(AppointmentRepository appointmentRepository,
                              StatusHistoryRepository statusHistoryRepository,
                              AvailabilityRepository availabilityRepository,
                              LeaveRepository leaveRepository,
                              AppointmentStatusPolicy statusPolicy,
                              AuthDoctorGateway authDoctorGateway,
                              ApplicationEventPublisher eventPublisher,
                              Clock clock,
                              int bookingWindowDays) {
        this(appointmentRepository, statusHistoryRepository, availabilityRepository, leaveRepository,
                null, statusPolicy, authDoctorGateway, eventPublisher, clock, bookingWindowDays, 30);
    }

    @Autowired
    public AppointmentService(AppointmentRepository appointmentRepository,
                              StatusHistoryRepository statusHistoryRepository,
                              AvailabilityRepository availabilityRepository,
                              LeaveRepository leaveRepository,
                              FeedbackRepository feedbackRepository,
                              AppointmentStatusPolicy statusPolicy,
                              AuthDoctorGateway authDoctorGateway,
                              ApplicationEventPublisher eventPublisher,
                              Clock clock,
                              @Value("${medidesk.scheduling.booking-window-days:30}") int bookingWindowDays,
                              @Value("${medidesk.feedback.submit-window-days:30}") int feedbackSubmitWindowDays) {
        this.appointmentRepository = appointmentRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.availabilityRepository = availabilityRepository;
        this.leaveRepository = leaveRepository;
        this.feedbackRepository = feedbackRepository;
        this.statusPolicy = statusPolicy;
        this.authDoctorGateway = authDoctorGateway;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
        this.bookingWindowDays = bookingWindowDays;
        this.feedbackSubmitWindowDays = feedbackSubmitWindowDays;
    }

    @Transactional
    public AppointmentResponse bookAppointment(BookAppointmentRequest request, AuthenticatedUser actor) {
        if (actor.role() == Role.DOCTOR) {
            throw new AccessDeniedException("Doctors cannot book appointments");
        }

        Long patientId = resolveBookingPatientId(request.patientId(), actor);
        Appointment saved = bookInternal(request.doctorId(), patientId, request.slotStart(), request.reason(), actor.userId());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public Page<AppointmentResponse> listAppointments(AppointmentStatus status,
                                                      LocalDate date,
                                                      Long doctorId,
                                                      Pageable pageable,
                                                      AuthenticatedUser actor) {
        Long effectiveDoctorId = doctorId;
        Long effectivePatientId = null;

        if (actor.role() == Role.PATIENT) {
            effectivePatientId = authDoctorGateway.getPatientByUserId(actor.userId()).id();
        } else if (actor.role() == Role.DOCTOR) {
            effectiveDoctorId = authDoctorGateway.getDoctorByUserId(actor.userId()).id();
        }

        LocalDateTime dayStart = date == null ? null : date.atStartOfDay();
        LocalDateTime dayEnd = date == null ? null : date.plusDays(1).atStartOfDay();

        Page<Appointment> page = appointmentRepository
                .searchAppointments(status, effectiveDoctorId, effectivePatientId, dayStart, dayEnd, pageable);
        return mapAppointmentPage(page, actor, effectivePatientId);
    }

    @Transactional(readOnly = true)
    public AppointmentResponse getAppointment(Long id, AuthenticatedUser actor) {
        Appointment appointment = findAppointmentOrThrow(id);
        Long actorPatientId = enforceReadAccess(appointment, actor);
        boolean feedbackSubmitted = feedbackRepository != null && feedbackRepository.existsByAppointmentId(id);
        boolean canGiveFeedback = computeCanGiveFeedback(appointment, actor, actorPatientId, feedbackSubmitted, null);
        return toResponse(appointment, feedbackSubmitted, canGiveFeedback);
    }

    @Transactional
    public AppointmentResponse changeStatus(Long id, ChangeStatusRequest request, AuthenticatedUser actor) {
        Appointment appointment = findAppointmentOrThrow(id);
        AppointmentStatus oldStatus = appointment.getStatus();
        AppointmentStatus newStatus = request.status();

        statusPolicy.validateTransition(oldStatus, newStatus);
        enforceStatusTransitionRules(appointment, newStatus, actor);

        appointment.setStatus(newStatus);
        Appointment saved = appointmentRepository.saveAndFlush(appointment);
        recordHistory(saved, oldStatus.name(), newStatus.name(), actor.userId(), trimToNull(request.note()));
        if (newStatus == AppointmentStatus.CANCELLED) {
            publishDomainEvent(RabbitConstants.APPOINTMENT_CANCELLED, saved);
        } else if (newStatus == AppointmentStatus.COMPLETED) {
            publishDomainEvent(RabbitConstants.APPOINTMENT_COMPLETED, saved);
        }
        return toResponse(saved);
    }

    @Transactional
    public AppointmentResponse reschedule(Long id, RescheduleAppointmentRequest request, AuthenticatedUser actor) {
        if (actor.role() == Role.DOCTOR) {
            throw new AccessDeniedException("Doctors cannot reschedule appointments");
        }

        Appointment existing = findAppointmentOrThrow(id);
        if (actor.role() == Role.PATIENT) {
            AuthPatientResponse patient = authDoctorGateway.getPatientByUserId(actor.userId());
            if (!existing.getPatientId().equals(patient.id())) {
                throw new AccessDeniedException("Patients can only reschedule their own appointments");
            }
            enforceTwoHourRule(existing.getSlotStart(), "reschedule");
        }

        statusPolicy.validateTransition(existing.getStatus(), AppointmentStatus.CANCELLED);
        if (request.newSlotStart().equals(existing.getSlotStart())) {
            throw new BusinessValidationException("New slot must be different from the current slot");
        }

        AppointmentStatus previousStatus = existing.getStatus();
        existing.setStatus(AppointmentStatus.CANCELLED);
        appointmentRepository.saveAndFlush(existing);
        recordHistory(
                existing,
                previousStatus.name(),
                AppointmentStatus.CANCELLED.name(),
                actor.userId(),
                "Rescheduled to " + request.newSlotStart()
        );
        publishDomainEvent(RabbitConstants.APPOINTMENT_CANCELLED, existing);

        String reason = request.reason() != null ? request.reason() : existing.getReason();
        Appointment rebooked = bookInternal(
                existing.getDoctorId(),
                existing.getPatientId(),
                request.newSlotStart(),
                reason,
                actor.userId()
        );
        return toResponse(rebooked);
    }

    @Transactional(readOnly = true)
    public List<StatusHistoryResponse> getHistory(Long id, AuthenticatedUser actor) {
        Appointment appointment = findAppointmentOrThrow(id);
        if (actor.role() == Role.DOCTOR) {
            AuthDoctorResponse doctor = authDoctorGateway.getDoctorByUserId(actor.userId());
            if (!appointment.getDoctorId().equals(doctor.id())) {
                throw new AccessDeniedException("Doctors can only view history for their own appointments");
            }
        }
        return statusHistoryRepository.findByAppointmentIdOrderByChangedAtAscIdAsc(id)
                .stream()
                .map(h -> new StatusHistoryResponse(
                        h.getId(),
                        appointment.getId(),
                        h.getOldStatus(),
                        h.getNewStatus(),
                        h.getChangedBy(),
                        h.getNote(),
                        h.getChangedAt()
                ))
                .toList();
    }

    private Appointment bookInternal(Long doctorId,
                                     Long patientId,
                                     LocalDateTime slotStart,
                                     String reason,
                                     Long bookedByUserId) {
        AuthDoctorResponse doctor = authDoctorGateway.getDoctor(doctorId);
        if (!doctor.active()) {
            throw new BusinessValidationException("Selected doctor is inactive");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        if (!slotStart.isAfter(now)) {
            throw new BusinessValidationException("Appointment slot must be in the future");
        }
        LocalDate slotDate = slotStart.toLocalDate();
        if (slotDate.isAfter(now.toLocalDate().plusDays(bookingWindowDays))) {
            throw new BusinessValidationException(
                    "Appointment date cannot be more than " + bookingWindowDays + " days in advance");
        }

        if (leaveRepository.existsByDoctorIdAndLeaveDate(doctorId, slotDate)) {
            throw new BusinessValidationException("Doctor is on leave on " + slotDate);
        }

        DoctorAvailability matchedWindow = findMatchingWindow(doctorId, slotStart);
        LocalDateTime slotEnd = slotStart.plusMinutes(matchedWindow.getSlotMinutes());

        if (appointmentRepository.existsActiveDoctorSlotConflict(
                doctorId, slotStart, slotEnd, AppointmentStatus.CANCELLED)) {
            throw new SlotAlreadyBookedException("Selected slot is no longer available");
        }
        if (appointmentRepository.existsOverlappingPatientAppointment(
                patientId, slotStart, slotEnd, AppointmentStatus.CANCELLED)) {
            throw new SlotAlreadyBookedException(
                    "Patient already has another active appointment during this time");
        }

        Appointment appointment = new Appointment();
        appointment.setAppointmentNo(AppointmentNumberGenerator.generate(slotDate));
        appointment.setDoctorId(doctorId);
        appointment.setPatientId(patientId);
        appointment.setSlotStart(slotStart);
        appointment.setSlotEnd(slotEnd);
        appointment.setStatus(AppointmentStatus.BOOKED);
        appointment.setReason(trimToNull(reason));
        appointment.setFeeSnapshot(doctor.consultationFee());
        appointment.setBookedBy(bookedByUserId);

        Appointment saved;
        try {
            saved = appointmentRepository.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException ex) {
            throw new SlotAlreadyBookedException("Selected slot is no longer available");
        }

        recordHistory(saved, null, AppointmentStatus.BOOKED.name(), bookedByUserId, "Appointment booked");
        publishDomainEvent(RabbitConstants.APPOINTMENT_BOOKED, saved);
        return saved;
    }

    private void publishDomainEvent(String routingKey, Appointment appointment) {
        String patientName = null;
        String doctorName = null;
        String specialization = null;

        if (RabbitConstants.APPOINTMENT_COMPLETED.equals(routingKey)) {
            AuthPatientResponse patient = authDoctorGateway.getPatient(appointment.getPatientId());
            AuthDoctorResponse doctor = authDoctorGateway.getDoctor(appointment.getDoctorId());
            if (patient != null) {
                patientName = patient.fullName();
            }
            if (doctor != null) {
                doctorName = doctor.fullName();
                specialization = doctor.specialization();
            }
        }

        AppointmentEvent payload = new AppointmentEvent(
                UUID.randomUUID().toString(),
                LocalDateTime.now(clock),
                routingKey,
                appointment.getId(),
                appointment.getAppointmentNo(),
                appointment.getPatientId(),
                appointment.getDoctorId(),
                appointment.getSlotStart(),
                appointment.getFeeSnapshot(),
                patientName,
                doctorName,
                specialization
        );
        eventPublisher.publishEvent(new AppointmentDomainEvent(routingKey, payload));
    }

    private Long resolveBookingPatientId(Long requestedPatientId, AuthenticatedUser actor) {
        if (actor.role() == Role.PATIENT) {
            AuthPatientResponse patient = authDoctorGateway.getPatientByUserId(actor.userId());
            if (!patient.active()) {
                throw new BusinessValidationException("Patient account is inactive");
            }
            if (requestedPatientId != null && !requestedPatientId.equals(patient.id())) {
                throw new AccessDeniedException("Patients can only book appointments for themselves");
            }
            return patient.id();
        }

        if (requestedPatientId == null) {
            throw new BusinessValidationException("patientId is required when booking on behalf of a patient");
        }
        AuthPatientResponse patient = authDoctorGateway.getPatient(requestedPatientId);
        if (!patient.active()) {
            throw new BusinessValidationException("Patient account is inactive");
        }
        return patient.id();
    }

    private DoctorAvailability findMatchingWindow(Long doctorId, LocalDateTime slotStart) {
        if (slotStart.getSecond() != 0 || slotStart.getNano() != 0) {
            throw new BusinessValidationException("Requested time does not match an available doctor slot");
        }
        byte dayOfWeek = (byte) slotStart.getDayOfWeek().getValue();
        LocalTime time = slotStart.toLocalTime();
        List<DoctorAvailability> windows = availabilityRepository
                .findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(doctorId, dayOfWeek);

        return windows.stream()
                .filter(w -> {
                    int minutes = w.getSlotMinutes();
                    LocalTime slotEndTime = time.plusMinutes(minutes);
                    long offsetMinutes = Duration.between(w.getStartTime(), time).toMinutes();
                    return !time.isBefore(w.getStartTime())
                            && !slotEndTime.isAfter(w.getEndTime())
                            && offsetMinutes >= 0
                            && offsetMinutes % minutes == 0;
                })
                .findFirst()
                .orElseThrow(() -> new BusinessValidationException(
                        "Requested time does not match an available doctor slot"));
    }

    private Long enforceReadAccess(Appointment appointment, AuthenticatedUser actor) {
        if (actor.role() == Role.PATIENT) {
            AuthPatientResponse patient = authDoctorGateway.getPatientByUserId(actor.userId());
            if (!appointment.getPatientId().equals(patient.id())) {
                throw new AccessDeniedException("Patients can only view their own appointments");
            }
            return patient.id();
        } else if (actor.role() == Role.DOCTOR) {
            AuthDoctorResponse doctor = authDoctorGateway.getDoctorByUserId(actor.userId());
            if (!appointment.getDoctorId().equals(doctor.id())) {
                throw new AccessDeniedException("Doctors can only view their own appointments");
            }
        }
        return null;
    }

    private void enforceStatusTransitionRules(Appointment appointment,
                                              AppointmentStatus targetStatus,
                                              AuthenticatedUser actor) {
        switch (targetStatus) {
            case CONFIRMED, CHECKED_IN -> {
                if (actor.role() != Role.RECEPTIONIST && actor.role() != Role.ADMIN) {
                    throw new AccessDeniedException("Only receptionists or admins can set status to " + targetStatus);
                }
            }
            case COMPLETED -> {
                if (actor.role() == Role.DOCTOR) {
                    AuthDoctorResponse doctor = authDoctorGateway.getDoctorByUserId(actor.userId());
                    if (!appointment.getDoctorId().equals(doctor.id())) {
                        throw new AccessDeniedException("Doctors can only complete their own appointments");
                    }
                } else if (actor.role() != Role.ADMIN) {
                    throw new AccessDeniedException("Only the assigned doctor or an admin can complete an appointment");
                }
            }
            case NO_SHOW -> {
                if (actor.role() == Role.DOCTOR) {
                    AuthDoctorResponse doctor = authDoctorGateway.getDoctorByUserId(actor.userId());
                    if (!appointment.getDoctorId().equals(doctor.id())) {
                        throw new AccessDeniedException("Doctors can only mark their own appointments as NO_SHOW");
                    }
                } else if (actor.role() != Role.RECEPTIONIST && actor.role() != Role.ADMIN) {
                    throw new AccessDeniedException("Patients cannot mark appointments as NO_SHOW");
                }
                if (!LocalDateTime.now(clock).isAfter(appointment.getSlotEnd())) {
                    throw new BusinessValidationException(
                            "Appointment can only be marked NO_SHOW after the slot end time has passed");
                }
            }
            case CANCELLED -> {
                if (actor.role() == Role.PATIENT) {
                    AuthPatientResponse patient = authDoctorGateway.getPatientByUserId(actor.userId());
                    if (!appointment.getPatientId().equals(patient.id())) {
                        throw new AccessDeniedException("Patients can only cancel their own appointments");
                    }
                    enforceTwoHourRule(appointment.getSlotStart(), "cancel");
                } else if (actor.role() == Role.DOCTOR) {
                    AuthDoctorResponse doctor = authDoctorGateway.getDoctorByUserId(actor.userId());
                    if (!appointment.getDoctorId().equals(doctor.id())) {
                        throw new AccessDeniedException("Doctors can only cancel their own appointments");
                    }
                }
            }
            case BOOKED -> throw new BusinessValidationException("Cannot transition to BOOKED");
        }
    }

    private void enforceTwoHourRule(LocalDateTime slotStart, String action) {
        if (LocalDateTime.now(clock).isAfter(slotStart.minusHours(2))) {
            throw new BusinessValidationException(
                    "Patients can only " + action + " an appointment at least 2 hours before the slot");
        }
    }

    private Appointment findAppointmentOrThrow(Long id) {
        return appointmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + id));
    }

    private void recordHistory(Appointment appointment,
                               String oldStatus,
                               String newStatus,
                               Long changedBy,
                               String note) {
        AppointmentStatusHistory history = new AppointmentStatusHistory();
        history.setAppointment(appointment);
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setChangedBy(changedBy);
        history.setNote(note);
        statusHistoryRepository.save(history);
    }

    private Page<AppointmentResponse> mapAppointmentPage(Page<Appointment> page,
                                                       AuthenticatedUser actor,
                                                       Long actorPatientId) {
        List<Appointment> items = page.getContent();
        if (items.isEmpty() || feedbackRepository == null) {
            return page.map(this::toResponse);
        }

        List<Long> allIds = items.stream().map(Appointment::getId).toList();
        Set<Long> feedbackIds = feedbackRepository.findByAppointmentIdIn(allIds).stream()
                .map(Feedback::getAppointmentId)
                .collect(Collectors.toSet());

        List<Long> eligibleCandidateIds = actor.role() == Role.PATIENT
                ? items.stream()
                        .filter(a -> a.getStatus() == AppointmentStatus.COMPLETED && !feedbackIds.contains(a.getId()))
                        .map(Appointment::getId)
                        .toList()
                : List.of();

        Map<Long, LocalDateTime> completedAtById = eligibleCandidateIds.isEmpty()
                ? Map.of()
                : statusHistoryRepository
                        .findLatestStatusEntries(eligibleCandidateIds, AppointmentStatus.COMPLETED.name())
                        .stream()
                        .collect(Collectors.toMap(
                                h -> h.getAppointment().getId(),
                                AppointmentStatusHistory::getChangedAt,
                                (first, second) -> first
                        ));

        return page.map(a -> {
            boolean submitted = feedbackIds.contains(a.getId());
            boolean canGive = computeCanGiveFeedback(
                    a, actor, actorPatientId, submitted, completedAtById.get(a.getId()));
            return toResponse(a, submitted, canGive);
        });
    }

    private boolean computeCanGiveFeedback(Appointment appointment,
                                           AuthenticatedUser actor,
                                           Long actorPatientId,
                                           boolean feedbackSubmitted,
                                           LocalDateTime preloadedCompletedAt) {
        if (feedbackRepository == null || actor.role() != Role.PATIENT) {
            return false;
        }
        if (feedbackSubmitted || appointment.getStatus() != AppointmentStatus.COMPLETED) {
            return false;
        }
        if (actorPatientId != null && !appointment.getPatientId().equals(actorPatientId)) {
            return false;
        }

        LocalDateTime completedAt = preloadedCompletedAt;
        if (completedAt == null) {
            completedAt = statusHistoryRepository
                    .findFirstByAppointmentIdAndNewStatusOrderByChangedAtDescIdDesc(
                            appointment.getId(), AppointmentStatus.COMPLETED.name())
                    .map(AppointmentStatusHistory::getChangedAt)
                    .orElse(appointment.getUpdatedAt() != null ? appointment.getUpdatedAt() : appointment.getSlotEnd());
        }

        return completedAt != null
                && !LocalDateTime.now(clock).isAfter(completedAt.plusDays(feedbackSubmitWindowDays));
    }

    private AppointmentResponse toResponse(Appointment a) {
        return toResponse(a, false, false);
    }

    private AppointmentResponse toResponse(Appointment a, boolean feedbackSubmitted, boolean canGiveFeedback) {
        return new AppointmentResponse(
                a.getId(),
                a.getAppointmentNo(),
                a.getDoctorId(),
                a.getPatientId(),
                a.getSlotStart(),
                a.getSlotEnd(),
                a.getStatus(),
                a.getReason(),
                a.getFeeSnapshot(),
                a.getBookedBy(),
                a.getVersion(),
                a.getCreatedAt(),
                a.getUpdatedAt(),
                feedbackSubmitted,
                canGiveFeedback
        );
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
