package com.medidesk.scheduling.service;

import com.medidesk.common.enums.Role;
import com.medidesk.scheduling.client.AuthDoctorGateway;
import com.medidesk.scheduling.client.AuthDoctorResponse;
import com.medidesk.scheduling.client.AuthPatientResponse;
import com.medidesk.scheduling.dto.request.CreateFeedbackRequest;
import com.medidesk.scheduling.dto.request.UpdateFeedbackRequest;
import com.medidesk.scheduling.dto.request.UpdateFeedbackVisibilityRequest;
import com.medidesk.scheduling.dto.response.AdminFeedbackResponse;
import com.medidesk.scheduling.dto.response.AdminFeedbackSummaryResponse;
import com.medidesk.scheduling.dto.response.DoctorRatingResponse;
import com.medidesk.scheduling.dto.response.FeedbackResponse;
import com.medidesk.scheduling.dto.response.PublicFeedbackResponse;
import com.medidesk.scheduling.entity.Appointment;
import com.medidesk.scheduling.entity.AppointmentStatusHistory;
import com.medidesk.scheduling.entity.DoctorRatingSummary;
import com.medidesk.scheduling.entity.Feedback;
import com.medidesk.scheduling.enums.AppointmentStatus;
import com.medidesk.scheduling.enums.FeedbackStatus;
import com.medidesk.scheduling.exception.BusinessValidationException;
import com.medidesk.scheduling.exception.DuplicateResourceException;
import com.medidesk.scheduling.exception.ResourceNotFoundException;
import com.medidesk.scheduling.repository.AppointmentRepository;
import com.medidesk.scheduling.repository.DoctorRatingSummaryRepository;
import com.medidesk.scheduling.repository.FeedbackRepository;
import com.medidesk.scheduling.repository.StatusHistoryRepository;
import com.medidesk.scheduling.security.AuthenticatedUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class FeedbackService {

    private static final int MAX_BULK_DOCTOR_IDS = 50;
    private static final int MAX_COMMENT_LENGTH = 500;
    private static final String VERIFIED_PATIENT_LABEL = "Verified patient";

    private final FeedbackRepository feedbackRepository;
    private final DoctorRatingSummaryRepository summaryRepository;
    private final AppointmentRepository appointmentRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final AuthDoctorGateway authDoctorGateway;
    private final Clock clock;
    private final int submitWindowDays;
    private final int editWindowDays;

    public FeedbackService(FeedbackRepository feedbackRepository,
                           DoctorRatingSummaryRepository summaryRepository,
                           AppointmentRepository appointmentRepository,
                           StatusHistoryRepository statusHistoryRepository,
                           AuthDoctorGateway authDoctorGateway,
                           Clock clock,
                           @Value("${medidesk.feedback.submit-window-days:30}") int submitWindowDays,
                           @Value("${medidesk.feedback.edit-window-days:7}") int editWindowDays) {
        this.feedbackRepository = feedbackRepository;
        this.summaryRepository = summaryRepository;
        this.appointmentRepository = appointmentRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.authDoctorGateway = authDoctorGateway;
        this.clock = clock;
        this.submitWindowDays = submitWindowDays;
        this.editWindowDays = editWindowDays;
    }

    @Transactional
    public FeedbackResponse createFeedback(Long appointmentId,
                                           CreateFeedbackRequest request,
                                           AuthenticatedUser actor) {
        if (actor.role() != Role.PATIENT) {
            throw new AccessDeniedException("Only patients can submit consultation feedback");
        }
        int rating = validateRating(request.rating());
        String sanitizedComment = sanitizeAndValidateComment(request.comment());

        Appointment appointment = findAppointmentOrThrow(appointmentId);
        AuthPatientResponse patient = authDoctorGateway.getPatientByUserId(actor.userId());
        if (!appointment.getPatientId().equals(patient.id())) {
            throw new AccessDeniedException("Patients can only give feedback for their own appointments");
        }
        if (appointment.getStatus() != AppointmentStatus.COMPLETED) {
            throw new BusinessValidationException("Feedback can only be submitted after the appointment is COMPLETED");
        }

        LocalDateTime completedAt = resolveCompletionTime(appointment);
        if (LocalDateTime.now(clock).isAfter(completedAt.plusDays(submitWindowDays))) {
            throw new BusinessValidationException(
                    "Feedback window of " + submitWindowDays + " days after completion has expired");
        }

        if (feedbackRepository.existsByAppointmentId(appointmentId)) {
            throw new DuplicateResourceException("Feedback has already been submitted for this appointment");
        }

        Feedback feedback = new Feedback();
        feedback.setAppointmentId(appointmentId);
        feedback.setDoctorId(appointment.getDoctorId());
        feedback.setPatientId(patient.id());
        feedback.setRating((byte) rating);
        feedback.setComment(sanitizedComment);
        feedback.setStatus(FeedbackStatus.VISIBLE);
        LocalDateTime now = LocalDateTime.now(clock);
        feedback.setCreatedAt(now);
        feedback.setUpdatedAt(now);

        Feedback saved;
        try {
            saved = feedbackRepository.saveAndFlush(feedback);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("Feedback has already been submitted for this appointment");
        }

        applySummaryDelta(appointment.getDoctorId(), null, rating);
        return toFeedbackResponse(saved, actor);
    }

    @Transactional(readOnly = true)
    public FeedbackResponse getAppointmentFeedback(Long appointmentId, AuthenticatedUser actor) {
        Appointment appointment = findAppointmentOrThrow(appointmentId);
        enforceAppointmentFeedbackReadAccess(appointment, actor);

        Feedback feedback = feedbackRepository.findByAppointmentId(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Feedback not found for appointment with id: " + appointmentId));
        return toFeedbackResponse(feedback, actor);
    }

    @Transactional
    public FeedbackResponse updateFeedback(Long appointmentId,
                                           UpdateFeedbackRequest request,
                                           AuthenticatedUser actor) {
        if (actor.role() != Role.PATIENT) {
            throw new AccessDeniedException("Only the patient who submitted feedback can edit it");
        }
        int newRating = validateRating(request.rating());
        String sanitizedComment = sanitizeAndValidateComment(request.comment());

        Appointment appointment = findAppointmentOrThrow(appointmentId);
        AuthPatientResponse patient = authDoctorGateway.getPatientByUserId(actor.userId());
        if (!appointment.getPatientId().equals(patient.id())) {
            throw new AccessDeniedException("Patients can only edit their own feedback");
        }

        Feedback feedback = feedbackRepository.findByAppointmentId(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Feedback not found for appointment with id: " + appointmentId));

        if (!isWithinEditWindow(feedback)) {
            throw new BusinessValidationException(
                    "Feedback can only be edited within " + editWindowDays + " days of submission");
        }

        int oldRating = feedback.getRating().intValue();
        feedback.setRating((byte) newRating);
        feedback.setComment(sanitizedComment);
        feedback.setUpdatedAt(LocalDateTime.now(clock));
        Feedback saved = feedbackRepository.saveAndFlush(feedback);

        applySummaryDelta(feedback.getDoctorId(), oldRating, newRating);
        return toFeedbackResponse(saved, actor);
    }

    @Transactional
    public void deleteFeedback(Long appointmentId, AuthenticatedUser actor) {
        if (actor.role() != Role.PATIENT && actor.role() != Role.ADMIN) {
            throw new AccessDeniedException("Only the owner patient or an admin can delete feedback");
        }

        Appointment appointment = findAppointmentOrThrow(appointmentId);
        if (actor.role() == Role.PATIENT) {
            AuthPatientResponse patient = authDoctorGateway.getPatientByUserId(actor.userId());
            if (!appointment.getPatientId().equals(patient.id())) {
                throw new AccessDeniedException("Patients can only delete their own feedback");
            }
        }

        Feedback feedback = feedbackRepository.findByAppointmentId(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Feedback not found for appointment with id: " + appointmentId));

        if (actor.role() == Role.PATIENT && !isWithinEditWindow(feedback)) {
            throw new BusinessValidationException(
                    "Feedback can only be deleted within " + editWindowDays + " days of submission");
        }

        int oldRating = feedback.getRating().intValue();
        Long doctorId = feedback.getDoctorId();
        feedbackRepository.delete(feedback);
        feedbackRepository.flush();

        applySummaryDelta(doctorId, oldRating, null);
    }

    @Transactional(readOnly = true)
    public DoctorRatingResponse getDoctorRating(Long doctorId) {
        return summaryRepository.findById(doctorId)
                .map(this::toDoctorRatingResponse)
                .orElseGet(() -> emptyRating(doctorId));
    }

    @Transactional(readOnly = true)
    public List<DoctorRatingResponse> getDoctorRatingsBulk(List<Long> doctorIds) {
        if (doctorIds == null || doctorIds.isEmpty()) {
            throw new BusinessValidationException("At least one doctorId is required");
        }
        List<Long> distinctIds = doctorIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (distinctIds.isEmpty()) {
            throw new BusinessValidationException("At least one valid doctorId is required");
        }
        if (distinctIds.size() > MAX_BULK_DOCTOR_IDS) {
            throw new BusinessValidationException(
                    "Cannot fetch ratings for more than " + MAX_BULK_DOCTOR_IDS + " doctors at once");
        }

        Map<Long, DoctorRatingSummary> byDoctor = summaryRepository.findByDoctorIdIn(distinctIds).stream()
                .collect(Collectors.toMap(DoctorRatingSummary::getDoctorId, Function.identity()));

        return distinctIds.stream()
                .map(id -> {
                    DoctorRatingSummary summary = byDoctor.get(id);
                    return summary != null ? toDoctorRatingResponse(summary) : emptyRating(id);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<PublicFeedbackResponse> getPublicDoctorFeedback(Long doctorId, Pageable pageable) {
        return feedbackRepository
                .findByDoctorIdAndStatusOrderByCreatedAtDescIdDesc(doctorId, FeedbackStatus.VISIBLE, pageable)
                .map(f -> new PublicFeedbackResponse(
                        f.getId(),
                        f.getRating().intValue(),
                        f.getComment(),
                        VERIFIED_PATIENT_LABEL,
                        f.getCreatedAt()
                ));
    }

    @Transactional
    public AdminFeedbackResponse updateVisibility(Long feedbackId,
                                                  UpdateFeedbackVisibilityRequest request,
                                                  AuthenticatedUser actor) {
        if (actor.role() != Role.ADMIN) {
            throw new AccessDeniedException("Only admins can change feedback visibility");
        }
        Feedback feedback = feedbackRepository.findById(feedbackId)
                .orElseThrow(() -> new ResourceNotFoundException("Feedback not found with id: " + feedbackId));
        feedback.setStatus(request.status());
        feedback.setUpdatedAt(LocalDateTime.now(clock));
        Feedback saved = feedbackRepository.saveAndFlush(feedback);
        return toAdminResponse(saved);
    }

    @Transactional(readOnly = true)
    public Page<AdminFeedbackResponse> listAdminFeedback(Long doctorId,
                                                         Integer rating,
                                                         Pageable pageable,
                                                         AuthenticatedUser actor) {
        if (actor.role() != Role.ADMIN) {
            throw new AccessDeniedException("Only admins can access feedback moderation");
        }
        if (rating != null && (rating < 1 || rating > 5)) {
            throw new BusinessValidationException("Rating filter must be between 1 and 5");
        }
        return feedbackRepository.searchAdminFeedback(doctorId, rating, pageable)
                .map(this::toAdminResponse);
    }

    @Transactional(readOnly = true)
    public AdminFeedbackSummaryResponse getAdminFeedbackSummary(AuthenticatedUser actor) {
        if (actor.role() != Role.ADMIN) {
            throw new AccessDeniedException("Only admins can access feedback summary");
        }
        long count = feedbackRepository.count();
        if (count == 0) {
            return new AdminFeedbackSummaryResponse(null, 0);
        }
        Double rawAvg = feedbackRepository.computeOverallAverageRating();
        BigDecimal rounded = rawAvg == null
                ? null
                : BigDecimal.valueOf(rawAvg).setScale(1, RoundingMode.HALF_UP);
        return new AdminFeedbackSummaryResponse(rounded, count);
    }

    private void applySummaryDelta(Long doctorId, Integer oldRating, Integer newRating) {
        summaryRepository.initRowIfAbsent(doctorId);
        DoctorRatingSummary summary = summaryRepository.findByDoctorIdForUpdate(doctorId)
                .orElseGet(() -> new DoctorRatingSummary(doctorId));
        summary.recordRatingDelta(oldRating, newRating);
        summaryRepository.saveAndFlush(summary);
    }

    private LocalDateTime resolveCompletionTime(Appointment appointment) {
        return statusHistoryRepository
                .findFirstByAppointmentIdAndNewStatusOrderByChangedAtDescIdDesc(
                        appointment.getId(), AppointmentStatus.COMPLETED.name())
                .map(AppointmentStatusHistory::getChangedAt)
                .orElse(appointment.getUpdatedAt() != null ? appointment.getUpdatedAt() : appointment.getSlotEnd());
    }

    private void enforceAppointmentFeedbackReadAccess(Appointment appointment, AuthenticatedUser actor) {
        if (actor.role() == Role.PATIENT) {
            AuthPatientResponse patient = authDoctorGateway.getPatientByUserId(actor.userId());
            if (!appointment.getPatientId().equals(patient.id())) {
                throw new AccessDeniedException("Patients can only view feedback for their own appointments");
            }
        } else if (actor.role() == Role.DOCTOR) {
            AuthDoctorResponse doctor = authDoctorGateway.getDoctorByUserId(actor.userId());
            if (!appointment.getDoctorId().equals(doctor.id())) {
                throw new AccessDeniedException("Doctors can only view feedback for their own appointments");
            }
        } else if (actor.role() != Role.RECEPTIONIST && actor.role() != Role.ADMIN) {
            throw new AccessDeniedException("Access denied");
        }
    }

    private boolean isWithinEditWindow(Feedback feedback) {
        if (feedback.getCreatedAt() == null) {
            return false;
        }
        return !LocalDateTime.now(clock).isAfter(feedback.getCreatedAt().plusDays(editWindowDays));
    }

    private int validateRating(Integer rating) {
        if (rating == null || rating < 1 || rating > 5) {
            throw new BusinessValidationException("Rating must be a whole number between 1 and 5");
        }
        return rating;
    }

    private String sanitizeAndValidateComment(String raw) {
        if (raw == null) {
            return null;
        }
        if (raw.length() > MAX_COMMENT_LENGTH) {
            throw new BusinessValidationException("Comment must not exceed 500 characters");
        }
        String cleaned = raw.replaceAll("[\\p{Cntrl}]+", " ").trim();
        if (cleaned.length() > MAX_COMMENT_LENGTH) {
            throw new BusinessValidationException("Comment must not exceed 500 characters");
        }
        return cleaned.isEmpty() ? null : cleaned;
    }

    private Appointment findAppointmentOrThrow(Long appointmentId) {
        return appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + appointmentId));
    }

    private FeedbackResponse toFeedbackResponse(Feedback f, AuthenticatedUser actor) {
        boolean withinWindow = isWithinEditWindow(f);
        boolean canEdit = actor.role() == Role.PATIENT && withinWindow;
        boolean canDelete = actor.role() == Role.ADMIN || canEdit;
        String visibleComment = (f.getStatus() == FeedbackStatus.HIDDEN
                && actor.role() != Role.ADMIN
                && actor.role() != Role.PATIENT)
                ? null
                : f.getComment();
        return new FeedbackResponse(
                f.getId(),
                f.getAppointmentId(),
                f.getDoctorId(),
                f.getRating().intValue(),
                visibleComment,
                f.getStatus(),
                canEdit,
                canDelete,
                f.getCreatedAt(),
                f.getUpdatedAt()
        );
    }

    private AdminFeedbackResponse toAdminResponse(Feedback f) {
        return new AdminFeedbackResponse(
                f.getId(),
                f.getAppointmentId(),
                f.getDoctorId(),
                f.getRating().intValue(),
                f.getComment(),
                f.getStatus(),
                f.getCreatedAt(),
                f.getUpdatedAt()
        );
    }

    private DoctorRatingResponse toDoctorRatingResponse(DoctorRatingSummary s) {
        BigDecimal avg = s.getRatingCount() > 0 && s.getAverageRating() != null
                ? s.getAverageRating().setScale(1, RoundingMode.HALF_UP)
                : null;
        return new DoctorRatingResponse(
                s.getDoctorId(),
                avg,
                s.getRatingCount(),
                buildDistribution(s)
        );
    }

    private DoctorRatingResponse emptyRating(Long doctorId) {
        Map<Integer, Integer> dist = new LinkedHashMap<>();
        for (int star = 5; star >= 1; star--) {
            dist.put(star, 0);
        }
        return new DoctorRatingResponse(doctorId, null, 0, dist);
    }

    private Map<Integer, Integer> buildDistribution(DoctorRatingSummary s) {
        Map<Integer, Integer> dist = new LinkedHashMap<>();
        dist.put(5, s.getCount5());
        dist.put(4, s.getCount4());
        dist.put(3, s.getCount3());
        dist.put(2, s.getCount2());
        dist.put(1, s.getCount1());
        return dist;
    }
}
