package com.medidesk.scheduling.service;

import com.medidesk.common.enums.Role;
import com.medidesk.scheduling.client.AuthDoctorGateway;
import com.medidesk.scheduling.client.AuthDoctorResponse;
import com.medidesk.scheduling.client.AuthPatientResponse;
import com.medidesk.scheduling.dto.request.BookAppointmentRequest;
import com.medidesk.scheduling.dto.request.ChangeStatusRequest;
import com.medidesk.scheduling.dto.request.RescheduleAppointmentRequest;
import com.medidesk.scheduling.dto.response.AppointmentResponse;
import com.medidesk.scheduling.entity.Appointment;
import com.medidesk.scheduling.entity.AppointmentStatusHistory;
import com.medidesk.scheduling.entity.DoctorAvailability;
import com.medidesk.scheduling.enums.AppointmentStatus;
import com.medidesk.scheduling.exception.BusinessValidationException;
import com.medidesk.scheduling.exception.SlotAlreadyBookedException;
import com.medidesk.scheduling.repository.AppointmentRepository;
import com.medidesk.scheduling.repository.AvailabilityRepository;
import com.medidesk.scheduling.repository.FeedbackRepository;
import com.medidesk.scheduling.repository.LeaveRepository;
import com.medidesk.scheduling.repository.StatusHistoryRepository;
import org.springframework.test.util.ReflectionTestUtils;
import com.medidesk.scheduling.security.AuthenticatedUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {

    @Mock
    private AppointmentRepository appointmentRepository;
    @Mock
    private StatusHistoryRepository statusHistoryRepository;
    @Mock
    private AvailabilityRepository availabilityRepository;
    @Mock
    private LeaveRepository leaveRepository;
    @Mock
    private FeedbackRepository feedbackRepository;
    @Mock
    private AuthDoctorGateway authDoctorGateway;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private AppointmentService appointmentService;

    private final AuthDoctorResponse activeDoctor = new AuthDoctorResponse(
            1L, 10L, "Dr. Sharma", "General Medicine", new BigDecimal("500.00"), true
    );
    private final AuthPatientResponse activePatient = new AuthPatientResponse(
            20L, 100L, "Rohan Verma", "patient@medidesk.test", true
    );
    private final AuthenticatedUser patientActor = new AuthenticatedUser(100L, "patient@medidesk.test", Role.PATIENT);
    private final AuthenticatedUser receptionistActor = new AuthenticatedUser(2L, "reception@medidesk.test", Role.RECEPTIONIST);

    // 2026-12-10 09:00 IST (Thursday)
    private final Clock fixedClock = Clock.fixed(
            LocalDateTime.of(2026, 12, 10, 9, 0).toInstant(ZoneOffset.ofHoursMinutes(5, 30)),
            ZoneOffset.ofHoursMinutes(5, 30)
    );

    @BeforeEach
    void setUp() {
        appointmentService = new AppointmentService(
                appointmentRepository,
                statusHistoryRepository,
                availabilityRepository,
                leaveRepository,
                feedbackRepository,
                new AppointmentStatusPolicy(),
                authDoctorGateway,
                eventPublisher,
                fixedClock,
                30,
                30
        );
    }

    @Test
    void bookAppointment_validPatientSlot_savesSnapshotAndHistory() {
        LocalDateTime slotStart = LocalDateTime.of(2026, 12, 11, 10, 0);
        DoctorAvailability window = availability(5, LocalTime.of(9, 0), LocalTime.of(13, 0), 30);

        when(authDoctorGateway.getPatientByUserId(100L)).thenReturn(activePatient);
        when(authDoctorGateway.getDoctor(1L)).thenReturn(activeDoctor);
        when(leaveRepository.existsByDoctorIdAndLeaveDate(1L, slotStart.toLocalDate())).thenReturn(false);
        when(availabilityRepository.findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(1L, (byte) 5))
                .thenReturn(List.of(window));
        when(appointmentRepository.existsActiveDoctorSlotConflict(eq(1L), any(), any(), eq(AppointmentStatus.CANCELLED)))
                .thenReturn(false);
        when(appointmentRepository.existsOverlappingPatientAppointment(eq(20L), any(), any(), eq(AppointmentStatus.CANCELLED)))
                .thenReturn(false);
        when(appointmentRepository.saveAndFlush(any(Appointment.class))).thenAnswer(inv -> {
            Appointment a = inv.getArgument(0);
            a.setId(55L);
            return a;
        });

        AppointmentResponse resp = appointmentService.bookAppointment(
                new BookAppointmentRequest(1L, null, slotStart, "Fever"),
                patientActor
        );

        assertEquals(55L, resp.id());
        assertEquals(new BigDecimal("500.00"), resp.feeSnapshot());
        assertEquals(AppointmentStatus.BOOKED, resp.status());
        assertEquals(slotStart.plusMinutes(30), resp.slotEnd());
        verify(statusHistoryRepository).save(any());
    }

    @Test
    void bookAppointment_dbUniqueConstraintViolation_throws409SlotAlreadyBooked() {
        LocalDateTime slotStart = LocalDateTime.of(2026, 12, 11, 10, 0);
        DoctorAvailability window = availability(5, LocalTime.of(9, 0), LocalTime.of(13, 0), 30);

        when(authDoctorGateway.getPatientByUserId(100L)).thenReturn(activePatient);
        when(authDoctorGateway.getDoctor(1L)).thenReturn(activeDoctor);
        when(leaveRepository.existsByDoctorIdAndLeaveDate(1L, slotStart.toLocalDate())).thenReturn(false);
        when(availabilityRepository.findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(1L, (byte) 5))
                .thenReturn(List.of(window));
        when(appointmentRepository.existsActiveDoctorSlotConflict(eq(1L), any(), any(), eq(AppointmentStatus.CANCELLED)))
                .thenReturn(false);
        when(appointmentRepository.existsOverlappingPatientAppointment(eq(20L), any(), any(), eq(AppointmentStatus.CANCELLED)))
                .thenReturn(false);
        when(appointmentRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq_active_slot"));

        assertThrows(SlotAlreadyBookedException.class, () ->
                appointmentService.bookAppointment(new BookAppointmentRequest(1L, null, slotStart, null), patientActor)
        );
    }

    @Test
    void bookAppointment_patientOverlapWithDifferentDoctor_throwsConflict() {
        LocalDateTime slotStart = LocalDateTime.of(2026, 12, 11, 10, 0);
        DoctorAvailability window = availability(5, LocalTime.of(9, 0), LocalTime.of(13, 0), 30);

        when(authDoctorGateway.getPatientByUserId(100L)).thenReturn(activePatient);
        when(authDoctorGateway.getDoctor(1L)).thenReturn(activeDoctor);
        when(leaveRepository.existsByDoctorIdAndLeaveDate(1L, slotStart.toLocalDate())).thenReturn(false);
        when(availabilityRepository.findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(1L, (byte) 5))
                .thenReturn(List.of(window));
        when(appointmentRepository.existsActiveDoctorSlotConflict(eq(1L), any(), any(), eq(AppointmentStatus.CANCELLED)))
                .thenReturn(false);
        when(appointmentRepository.existsOverlappingPatientAppointment(eq(20L), any(), any(), eq(AppointmentStatus.CANCELLED)))
                .thenReturn(true);

        assertThrows(SlotAlreadyBookedException.class, () ->
                appointmentService.bookAppointment(new BookAppointmentRequest(1L, null, slotStart, null), patientActor)
        );
    }

    @Test
    void cancelAppointment_patientWithinTwoHours_throwsValidationException() {
        Appointment appt = sampleAppointment(AppointmentStatus.BOOKED, LocalDateTime.of(2026, 12, 10, 10, 30));
        when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appt));
        when(authDoctorGateway.getPatientByUserId(100L)).thenReturn(activePatient);

        assertThrows(BusinessValidationException.class, () ->
                appointmentService.changeStatus(1L, new ChangeStatusRequest(AppointmentStatus.CANCELLED, "Too late"), patientActor)
        );
    }

    @Test
    void cancelAppointment_receptionistWithinTwoHours_succeeds() {
        Appointment appt = sampleAppointment(AppointmentStatus.BOOKED, LocalDateTime.of(2026, 12, 10, 10, 30));
        when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appt));
        when(appointmentRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponse resp = appointmentService.changeStatus(
                1L, new ChangeStatusRequest(AppointmentStatus.CANCELLED, "Walk-in cancelled"), receptionistActor
        );

        assertEquals(AppointmentStatus.CANCELLED, resp.status());
        verify(statusHistoryRepository).save(any());
    }

    @Test
    void markNoShow_beforeSlotEnd_throwsValidationException() {
        // clock is 09:00; slot ends at 10:30
        Appointment appt = sampleAppointment(AppointmentStatus.CONFIRMED, LocalDateTime.of(2026, 12, 10, 10, 0));
        when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appt));

        assertThrows(BusinessValidationException.class, () ->
                appointmentService.changeStatus(1L, new ChangeStatusRequest(AppointmentStatus.NO_SHOW, null), receptionistActor)
        );
    }

    @Test
    void markNoShow_afterSlotEnd_succeeds() {
        // clock is 09:00; slot ended at 08:30
        Appointment appt = sampleAppointment(AppointmentStatus.CONFIRMED, LocalDateTime.of(2026, 12, 10, 8, 0));
        when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appt));
        when(appointmentRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponse resp = appointmentService.changeStatus(
                1L, new ChangeStatusRequest(AppointmentStatus.NO_SHOW, "Patient did not arrive"), receptionistActor
        );

        assertEquals(AppointmentStatus.NO_SHOW, resp.status());
    }

    @Test
    void getAppointment_otherPatient_throwsAccessDenied() {
        Appointment appt = sampleAppointment(AppointmentStatus.BOOKED, LocalDateTime.of(2026, 12, 11, 10, 0));
        appt.setPatientId(999L);
        when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appt));
        when(authDoctorGateway.getPatientByUserId(100L)).thenReturn(activePatient);

        assertThrows(AccessDeniedException.class, () -> appointmentService.getAppointment(1L, patientActor));
    }

    @Test
    void reschedule_validNewSlot_cancelsOldAndBooksNew() {
        LocalDateTime oldSlot = LocalDateTime.of(2026, 12, 11, 10, 0);
        LocalDateTime newSlot = LocalDateTime.of(2026, 12, 11, 11, 0);
        Appointment existing = sampleAppointment(AppointmentStatus.CONFIRMED, oldSlot);
        DoctorAvailability window = availability(5, LocalTime.of(9, 0), LocalTime.of(13, 0), 30);

        when(appointmentRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(authDoctorGateway.getPatientByUserId(100L)).thenReturn(activePatient);
        when(authDoctorGateway.getDoctor(1L)).thenReturn(activeDoctor);
        when(leaveRepository.existsByDoctorIdAndLeaveDate(1L, newSlot.toLocalDate())).thenReturn(false);
        when(availabilityRepository.findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(1L, (byte) 5))
                .thenReturn(List.of(window));
        when(appointmentRepository.existsActiveDoctorSlotConflict(eq(1L), any(), any(), eq(AppointmentStatus.CANCELLED)))
                .thenReturn(false);
        when(appointmentRepository.existsOverlappingPatientAppointment(eq(20L), any(), any(), eq(AppointmentStatus.CANCELLED)))
                .thenReturn(false);
        when(appointmentRepository.saveAndFlush(any(Appointment.class))).thenAnswer(inv -> {
            Appointment a = inv.getArgument(0);
            if (a.getId() == null) a.setId(2L);
            return a;
        });

        AppointmentResponse resp = appointmentService.reschedule(
                1L, new RescheduleAppointmentRequest(newSlot, "Moved slot"), patientActor
        );

        assertEquals(2L, resp.id());
        assertEquals(AppointmentStatus.BOOKED, resp.status());
        assertEquals(AppointmentStatus.CANCELLED, existing.getStatus());
        verify(statusHistoryRepository, times(2)).save(any());
        verify(eventPublisher, times(2)).publishEvent(any(com.medidesk.scheduling.messaging.AppointmentDomainEvent.class));
    }

    @Test
    void completeAppointment_publishesCompletedDomainEvent() {
        Appointment appt = sampleAppointment(AppointmentStatus.CHECKED_IN, LocalDateTime.of(2026, 12, 10, 8, 0));
        when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appt));
        when(authDoctorGateway.getPatient(20L)).thenReturn(activePatient);
        when(authDoctorGateway.getDoctor(1L)).thenReturn(activeDoctor);
        when(appointmentRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        AuthenticatedUser admin = new AuthenticatedUser(1L, "admin@medidesk.test", Role.ADMIN);
        AppointmentResponse resp = appointmentService.changeStatus(
                1L, new ChangeStatusRequest(AppointmentStatus.COMPLETED, "Visit done"), admin
        );

        assertEquals(AppointmentStatus.COMPLETED, resp.status());
        verify(eventPublisher).publishEvent(argThat((Object e) ->
                e instanceof com.medidesk.scheduling.messaging.AppointmentDomainEvent de
                        && com.medidesk.common.event.RabbitConstants.APPOINTMENT_COMPLETED.equals(de.routingKey())
                        && "Rohan Verma".equals(de.payload().patientName())
                        && "Dr. Sharma".equals(de.payload().doctorName())
                        && "General Medicine".equals(de.payload().specialization())
                        && "APT-261210-TEST01".equals(de.payload().appointmentNo())
                        && appt.getSlotStart().equals(de.payload().slotStart())
        ));
    }

    @Test
    void getAppointment_computesFeedbackEligibilityFlagsForOwnerPatient() {
        Appointment appt = sampleAppointment(AppointmentStatus.COMPLETED, LocalDateTime.of(2026, 12, 8, 10, 0));
        AppointmentStatusHistory hist = new AppointmentStatusHistory();
        hist.setAppointment(appt);
        hist.setNewStatus("COMPLETED");
        ReflectionTestUtils.setField(hist, "changedAt", LocalDateTime.of(2026, 12, 8, 10, 30));

        when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appt));
        when(authDoctorGateway.getPatientByUserId(100L)).thenReturn(activePatient);
        when(feedbackRepository.existsByAppointmentId(1L)).thenReturn(false);
        when(statusHistoryRepository.findFirstByAppointmentIdAndNewStatusOrderByChangedAtDescIdDesc(1L, "COMPLETED"))
                .thenReturn(Optional.of(hist));

        AppointmentResponse eligible = appointmentService.getAppointment(1L, patientActor);
        assertFalse(eligible.feedbackSubmitted());
        assertTrue(eligible.canGiveFeedback());

        when(feedbackRepository.existsByAppointmentId(1L)).thenReturn(true);
        AppointmentResponse submitted = appointmentService.getAppointment(1L, patientActor);
        assertTrue(submitted.feedbackSubmitted());
        assertFalse(submitted.canGiveFeedback());

        when(feedbackRepository.existsByAppointmentId(1L)).thenReturn(false);
        ReflectionTestUtils.setField(hist, "changedAt", LocalDateTime.of(2026, 11, 1, 10, 30));
        AppointmentResponse expired = appointmentService.getAppointment(1L, patientActor);
        assertFalse(expired.canGiveFeedback());
    }

    private Appointment sampleAppointment(AppointmentStatus status, LocalDateTime slotStart) {
        Appointment a = new Appointment();
        a.setId(1L);
        a.setAppointmentNo("APT-261210-TEST01");
        a.setDoctorId(1L);
        a.setPatientId(20L);
        a.setSlotStart(slotStart);
        a.setSlotEnd(slotStart.plusMinutes(30));
        a.setStatus(status);
        a.setFeeSnapshot(new BigDecimal("500.00"));
        a.setBookedBy(100L);
        return a;
    }

    private DoctorAvailability availability(int dayOfWeek, LocalTime start, LocalTime end, int minutes) {
        DoctorAvailability a = new DoctorAvailability();
        a.setDoctorId(1L);
        a.setDayOfWeek((byte) dayOfWeek);
        a.setStartTime(start);
        a.setEndTime(end);
        a.setSlotMinutes(minutes);
        return a;
    }
}
