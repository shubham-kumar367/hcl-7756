package com.medidesk.scheduling.service;

import com.medidesk.common.enums.Role;
import com.medidesk.scheduling.client.AuthDoctorGateway;
import com.medidesk.scheduling.client.AuthPatientResponse;
import com.medidesk.scheduling.dto.request.CreateFeedbackRequest;
import com.medidesk.scheduling.dto.request.UpdateFeedbackRequest;
import com.medidesk.scheduling.dto.request.UpdateFeedbackVisibilityRequest;
import com.medidesk.scheduling.dto.response.AdminFeedbackResponse;
import com.medidesk.scheduling.dto.response.DoctorRatingResponse;
import com.medidesk.scheduling.dto.response.FeedbackResponse;
import com.medidesk.scheduling.entity.Appointment;
import com.medidesk.scheduling.entity.AppointmentStatusHistory;
import com.medidesk.scheduling.entity.DoctorRatingSummary;
import com.medidesk.scheduling.entity.Feedback;
import com.medidesk.scheduling.enums.AppointmentStatus;
import com.medidesk.scheduling.enums.FeedbackStatus;
import com.medidesk.scheduling.exception.BusinessValidationException;
import com.medidesk.scheduling.exception.DuplicateResourceException;
import com.medidesk.scheduling.repository.AppointmentRepository;
import com.medidesk.scheduling.repository.DoctorRatingSummaryRepository;
import com.medidesk.scheduling.repository.FeedbackRepository;
import com.medidesk.scheduling.repository.StatusHistoryRepository;
import com.medidesk.scheduling.security.AuthenticatedUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FeedbackServiceTest {

    @Mock
    private FeedbackRepository feedbackRepository;
    @Mock
    private DoctorRatingSummaryRepository summaryRepository;
    @Mock
    private AppointmentRepository appointmentRepository;
    @Mock
    private StatusHistoryRepository statusHistoryRepository;
    @Mock
    private AuthDoctorGateway authDoctorGateway;

    private FeedbackService feedbackService;

    private final Clock fixedClock = Clock.fixed(
            LocalDateTime.of(2026, 12, 30, 12, 0).toInstant(ZoneOffset.ofHoursMinutes(5, 30)),
            ZoneOffset.ofHoursMinutes(5, 30)
    );
    private final AuthenticatedUser patientActor = new AuthenticatedUser(100L, "patient@medidesk.test", Role.PATIENT);
    private final AuthenticatedUser adminActor = new AuthenticatedUser(1L, "admin@medidesk.test", Role.ADMIN);
    private final AuthenticatedUser doctorActor = new AuthenticatedUser(10L, "doctor@medidesk.test", Role.DOCTOR);
    private final AuthPatientResponse ownerPatient = new AuthPatientResponse(20L, 100L, "Rohan Verma", "patient@medidesk.test", true);

    @BeforeEach
    void setUp() {
        feedbackService = new FeedbackService(
                feedbackRepository,
                summaryRepository,
                appointmentRepository,
                statusHistoryRepository,
                authDoctorGateway,
                fixedClock,
                30,
                7
        );
    }

    @Test
    void createFeedback_valid_stripsControlCharsUpdatesRoundingAndDistribution() {
        Appointment appt = completedAppointment(11L, 1L, 20L, LocalDateTime.of(2026, 12, 28, 10, 0));
        DoctorRatingSummary summary = new DoctorRatingSummary(1L);
        summary.recordRatingDelta(null, 5);
        summary.recordRatingDelta(null, 5); // 2 x 5 = 10 -> adding 4 makes 14/3 = 4.666 -> 4.7

        when(appointmentRepository.findById(11L)).thenReturn(Optional.of(appt));
        when(authDoctorGateway.getPatientByUserId(100L)).thenReturn(ownerPatient);
        when(statusHistoryRepository.findFirstByAppointmentIdAndNewStatusOrderByChangedAtDescIdDesc(11L, "COMPLETED"))
                .thenReturn(Optional.of(completedHistory(appt, LocalDateTime.of(2026, 12, 28, 10, 30))));
        when(feedbackRepository.existsByAppointmentId(11L)).thenReturn(false);
        when(feedbackRepository.saveAndFlush(any(Feedback.class))).thenAnswer(inv -> {
            Feedback f = inv.getArgument(0);
            f.setId(77L);
            return f;
        });
        when(summaryRepository.findByDoctorIdForUpdate(1L)).thenReturn(Optional.of(summary));
        when(summaryRepository.saveAndFlush(any(DoctorRatingSummary.class))).thenAnswer(inv -> inv.getArgument(0));

        FeedbackResponse response = feedbackService.createFeedback(
                11L,
                new CreateFeedbackRequest(4, "  Great\tconsultation\u0007experience! \n "),
                patientActor
        );

        assertEquals(77L, response.id());
        assertEquals(4, response.rating());
        assertEquals("Great consultation experience!", response.comment());
        assertTrue(response.canEdit());
        assertTrue(response.canDelete());

        assertEquals(3, summary.getRatingCount());
        assertEquals(14, summary.getRatingSum());
        assertEquals(new BigDecimal("4.70"), summary.getAverageRating());
        assertEquals(2, summary.getCount5());
        assertEquals(1, summary.getCount4());
    }

    @Test
    void editAndDeleteFeedback_updatesSummaryAccurately() {
        Appointment appt = completedAppointment(11L, 1L, 20L, LocalDateTime.of(2026, 12, 28, 10, 0));
        Feedback existing = new Feedback();
        existing.setId(50L);
        existing.setAppointmentId(11L);
        existing.setDoctorId(1L);
        existing.setPatientId(20L);
        existing.setRating((byte) 2);
        existing.setComment("Initial");
        existing.setStatus(FeedbackStatus.VISIBLE);
        existing.setCreatedAt(LocalDateTime.of(2026, 12, 29, 9, 0));

        DoctorRatingSummary summary = new DoctorRatingSummary(1L);
        summary.recordRatingDelta(null, 2);

        when(appointmentRepository.findById(11L)).thenReturn(Optional.of(appt));
        when(authDoctorGateway.getPatientByUserId(100L)).thenReturn(ownerPatient);
        when(feedbackRepository.findByAppointmentId(11L)).thenReturn(Optional.of(existing));
        when(feedbackRepository.saveAndFlush(any(Feedback.class))).thenAnswer(inv -> inv.getArgument(0));
        when(summaryRepository.findByDoctorIdForUpdate(1L)).thenReturn(Optional.of(summary));
        when(summaryRepository.saveAndFlush(any(DoctorRatingSummary.class))).thenAnswer(inv -> inv.getArgument(0));

        FeedbackResponse edited = feedbackService.updateFeedback(
                11L, new UpdateFeedbackRequest(5, "Actually very thorough"), patientActor);
        assertEquals(5, edited.rating());
        assertEquals(1, summary.getRatingCount());
        assertEquals(5, summary.getRatingSum());
        assertEquals(0, summary.getCount2());
        assertEquals(1, summary.getCount5());
        assertEquals(new BigDecimal("5.00"), summary.getAverageRating());

        feedbackService.deleteFeedback(11L, patientActor);
        assertEquals(0, summary.getRatingCount());
        assertEquals(0, summary.getRatingSum());
        assertEquals(0, summary.getCount5());
        assertNull(summary.getAverageRating());
    }

    @Test
    void eligibilityChecks_rejectNotCompletedNotOwnerDuplicateAndExpiredWindows() {
        Appointment booked = completedAppointment(12L, 1L, 20L, LocalDateTime.of(2026, 12, 29, 10, 0));
        booked.setStatus(AppointmentStatus.BOOKED);
        when(appointmentRepository.findById(12L)).thenReturn(Optional.of(booked));
        when(authDoctorGateway.getPatientByUserId(100L)).thenReturn(ownerPatient);
        assertThrows(BusinessValidationException.class,
                () -> feedbackService.createFeedback(12L, new CreateFeedbackRequest(5, "ok"), patientActor));

        Appointment otherPatientAppt = completedAppointment(13L, 1L, 999L, LocalDateTime.of(2026, 12, 29, 10, 0));
        when(appointmentRepository.findById(13L)).thenReturn(Optional.of(otherPatientAppt));
        assertThrows(AccessDeniedException.class,
                () -> feedbackService.createFeedback(13L, new CreateFeedbackRequest(5, "ok"), patientActor));

        assertThrows(AccessDeniedException.class,
                () -> feedbackService.createFeedback(13L, new CreateFeedbackRequest(5, "ok"), doctorActor));

        Appointment expiredAppt = completedAppointment(14L, 1L, 20L, LocalDateTime.of(2026, 11, 20, 10, 0));
        when(appointmentRepository.findById(14L)).thenReturn(Optional.of(expiredAppt));
        when(statusHistoryRepository.findFirstByAppointmentIdAndNewStatusOrderByChangedAtDescIdDesc(14L, "COMPLETED"))
                .thenReturn(Optional.of(completedHistory(expiredAppt, LocalDateTime.of(2026, 11, 20, 10, 30))));
        assertThrows(BusinessValidationException.class,
                () -> feedbackService.createFeedback(14L, new CreateFeedbackRequest(4, "Late"), patientActor));

        Appointment duplicateAppt = completedAppointment(15L, 1L, 20L, LocalDateTime.of(2026, 12, 29, 10, 0));
        when(appointmentRepository.findById(15L)).thenReturn(Optional.of(duplicateAppt));
        when(statusHistoryRepository.findFirstByAppointmentIdAndNewStatusOrderByChangedAtDescIdDesc(15L, "COMPLETED"))
                .thenReturn(Optional.of(completedHistory(duplicateAppt, LocalDateTime.of(2026, 12, 29, 10, 30))));
        when(feedbackRepository.existsByAppointmentId(15L)).thenReturn(true);
        assertThrows(DuplicateResourceException.class,
                () -> feedbackService.createFeedback(15L, new CreateFeedbackRequest(4, "Again"), patientActor));

        Appointment editWindowAppt = completedAppointment(16L, 1L, 20L, LocalDateTime.of(2026, 12, 15, 10, 0));
        Feedback oldFeedback = new Feedback();
        oldFeedback.setId(88L);
        oldFeedback.setAppointmentId(16L);
        oldFeedback.setDoctorId(1L);
        oldFeedback.setPatientId(20L);
        oldFeedback.setRating((byte) 3);
        oldFeedback.setCreatedAt(LocalDateTime.of(2026, 12, 20, 10, 0)); // 10 days ago > 7-day window
        when(appointmentRepository.findById(16L)).thenReturn(Optional.of(editWindowAppt));
        when(feedbackRepository.findByAppointmentId(16L)).thenReturn(Optional.of(oldFeedback));
        assertThrows(BusinessValidationException.class,
                () -> feedbackService.updateFeedback(16L, new UpdateFeedbackRequest(5, "Too late"), patientActor));
    }

    @Test
    void validationChecks_rejectOutOfRangeRatingsAndOversizedComments() {
        assertThrows(BusinessValidationException.class,
                () -> feedbackService.createFeedback(11L, new CreateFeedbackRequest(0, "Bad"), patientActor));
        assertThrows(BusinessValidationException.class,
                () -> feedbackService.createFeedback(11L, new CreateFeedbackRequest(6, "Great"), patientActor));
        assertThrows(BusinessValidationException.class,
                () -> feedbackService.createFeedback(11L, new CreateFeedbackRequest(4, "x".repeat(501)), patientActor));
    }

    @Test
    void getDoctorRating_whenNoRatings_returnsNullAverageAndZeroCounts() {
        when(summaryRepository.findById(99L)).thenReturn(Optional.empty());

        DoctorRatingResponse rating = feedbackService.getDoctorRating(99L);

        assertNull(rating.averageRating());
        assertEquals(0, rating.ratingCount());
        assertEquals(0, rating.distribution().get(5));
        assertEquals(0, rating.distribution().get(1));
    }

    @Test
    void getDoctorRatingsBulk_moreThan50Ids_throwsValidationError() {
        List<Long> tooMany = java.util.stream.LongStream.rangeClosed(1, 51).boxed().toList();
        assertThrows(BusinessValidationException.class, () -> feedbackService.getDoctorRatingsBulk(tooMany));
    }

    @Test
    void updateVisibility_hidingCommentPreservesSummaryCounts() {
        Feedback fb = new Feedback();
        fb.setId(30L);
        fb.setAppointmentId(11L);
        fb.setDoctorId(1L);
        fb.setPatientId(20L);
        fb.setRating((byte) 5);
        fb.setComment("Hidden comment");
        fb.setStatus(FeedbackStatus.VISIBLE);

        when(feedbackRepository.findById(30L)).thenReturn(Optional.of(fb));
        when(feedbackRepository.saveAndFlush(any(Feedback.class))).thenAnswer(inv -> inv.getArgument(0));

        AdminFeedbackResponse updated = feedbackService.updateVisibility(
                30L, new UpdateFeedbackVisibilityRequest(FeedbackStatus.HIDDEN), adminActor);

        assertEquals(FeedbackStatus.HIDDEN, updated.status());
        verify(summaryRepository, never()).findByDoctorIdForUpdate(any());
    }

    private Appointment completedAppointment(Long id, Long doctorId, Long patientId, LocalDateTime slotStart) {
        Appointment a = new Appointment();
        a.setId(id);
        a.setAppointmentNo("APT-TEST-" + id);
        a.setDoctorId(doctorId);
        a.setPatientId(patientId);
        a.setSlotStart(slotStart);
        a.setSlotEnd(slotStart.plusMinutes(30));
        a.setStatus(AppointmentStatus.COMPLETED);
        a.setFeeSnapshot(new BigDecimal("500.00"));
        a.setBookedBy(100L);
        ReflectionTestUtils.setField(a, "updatedAt", slotStart.plusMinutes(30));
        return a;
    }

    private AppointmentStatusHistory completedHistory(Appointment appt, LocalDateTime changedAt) {
        AppointmentStatusHistory h = new AppointmentStatusHistory();
        h.setAppointment(appt);
        h.setOldStatus("CHECKED_IN");
        h.setNewStatus("COMPLETED");
        h.setChangedBy(10L);
        ReflectionTestUtils.setField(h, "changedAt", changedAt);
        return h;
    }
}
