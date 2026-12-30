package com.medidesk.scheduling.config;

import com.medidesk.scheduling.entity.*;
import com.medidesk.scheduling.enums.AppointmentStatus;
import com.medidesk.scheduling.enums.FeedbackStatus;
import com.medidesk.scheduling.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Seeds default weekday availability, sample appointments, and dev-only consultation feedback.
 */
@Component
@ConditionalOnProperty(name = "medidesk.scheduling.seed-enabled", havingValue = "true")
public class SchedulingSeedData implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SchedulingSeedData.class);

    private final AvailabilityRepository availabilityRepository;
    private final AppointmentRepository appointmentRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final FeedbackRepository feedbackRepository;
    private final DoctorRatingSummaryRepository summaryRepository;

    public SchedulingSeedData(AvailabilityRepository availabilityRepository,
                              AppointmentRepository appointmentRepository,
                              StatusHistoryRepository statusHistoryRepository,
                              FeedbackRepository feedbackRepository,
                              DoctorRatingSummaryRepository summaryRepository) {
        this.availabilityRepository = availabilityRepository;
        this.appointmentRepository = appointmentRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.feedbackRepository = feedbackRepository;
        this.summaryRepository = summaryRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (availabilityRepository.count() == 0) {
            for (long doctorId : List.of(1L, 2L)) {
                for (byte day = 1; day <= 6; day++) {
                    DoctorAvailability morning = new DoctorAvailability();
                    morning.setDoctorId(doctorId);
                    morning.setDayOfWeek(day);
                    morning.setStartTime(LocalTime.of(9, 0));
                    morning.setEndTime(LocalTime.of(13, 0));
                    morning.setSlotMinutes(30);
                    availabilityRepository.save(morning);
                }
            }
            log.info("Seeded default weekly availability for demo doctors 1 and 2");
        }

        if (appointmentRepository.count() == 0) {
            LocalDate today = LocalDate.now();
            LocalDate yesterday = today.minusDays(1);
            LocalDate twoDaysAgo = today.minusDays(2);
            LocalDate tomorrow = today.plusDays(1);

            Appointment completed1 = saveCompletedSeed(
                    "APT-SEED-0001", 1L, 1L, today, LocalTime.of(9, 0),
                    "Annual health checkup", "500.00", 5L, 3L);

            Appointment upcoming = new Appointment();
            upcoming.setAppointmentNo("APT-SEED-0002");
            upcoming.setDoctorId(2L);
            upcoming.setPatientId(1L);
            upcoming.setSlotStart(LocalDateTime.of(tomorrow, LocalTime.of(10, 0)));
            upcoming.setSlotEnd(LocalDateTime.of(tomorrow, LocalTime.of(10, 30)));
            upcoming.setStatus(AppointmentStatus.CONFIRMED);
            upcoming.setReason("Pediatric follow-up");
            upcoming.setFeeSnapshot(new BigDecimal("650.00"));
            upcoming.setBookedBy(5L);
            Appointment savedUpcoming = appointmentRepository.save(upcoming);
            saveHistory(savedUpcoming, null, "BOOKED", 5L, "Demo seeded booking");
            saveHistory(savedUpcoming, "BOOKED", "CONFIRMED", 2L, "Confirmed by front desk");

            Appointment completed2 = saveCompletedSeed(
                    "APT-SEED-0003", 1L, 2L, yesterday, LocalTime.of(10, 30),
                    "Seasonal fever consultation", "500.00", 6L, 3L);
            Appointment completed3 = saveCompletedSeed(
                    "APT-SEED-0004", 2L, 2L, twoDaysAgo, LocalTime.of(11, 0),
                    "Routine wellness review", "650.00", 6L, 4L);
            saveCompletedSeed(
                    "APT-SEED-0005", 2L, 1L, yesterday, LocalTime.of(11, 30),
                    "Vaccination follow-up", "650.00", 5L, 4L);

            seedFeedbackIfEmpty(completed1, 5, "Very attentive and explained the test report clearly.");
            seedFeedbackIfEmpty(completed2, 4, "Short wait time and helpful prescription guidance.");
            seedFeedbackIfEmpty(completed3, 5, "Friendly pediatric care and calm diagnosis.");
            log.info("Seeded sample appointments and demo feedback in scheduling_db");
        }
    }

    private Appointment saveCompletedSeed(String apptNo,
                                          Long doctorId,
                                          Long patientId,
                                          LocalDate date,
                                          LocalTime startTime,
                                          String reason,
                                          String fee,
                                          Long bookedBy,
                                          Long doctorUserId) {
        Appointment appt = new Appointment();
        appt.setAppointmentNo(apptNo);
        appt.setDoctorId(doctorId);
        appt.setPatientId(patientId);
        appt.setSlotStart(LocalDateTime.of(date, startTime));
        appt.setSlotEnd(LocalDateTime.of(date, startTime.plusMinutes(30)));
        appt.setStatus(AppointmentStatus.COMPLETED);
        appt.setReason(reason);
        appt.setFeeSnapshot(new BigDecimal(fee));
        appt.setBookedBy(bookedBy);
        Appointment saved = appointmentRepository.save(appt);
        saveHistory(saved, null, "BOOKED", bookedBy, "Demo seeded booking");
        saveHistory(saved, "CHECKED_IN", "COMPLETED", doctorUserId, "Consultation completed");
        return saved;
    }

    private void seedFeedbackIfEmpty(Appointment appt, int rating, String comment) {
        if (feedbackRepository.existsByAppointmentId(appt.getId())) {
            return;
        }
        Feedback fb = new Feedback();
        fb.setAppointmentId(appt.getId());
        fb.setDoctorId(appt.getDoctorId());
        fb.setPatientId(appt.getPatientId());
        fb.setRating((byte) rating);
        fb.setComment(comment);
        fb.setStatus(FeedbackStatus.VISIBLE);
        feedbackRepository.save(fb);

        summaryRepository.initRowIfAbsent(appt.getDoctorId());
        DoctorRatingSummary summary = summaryRepository.findByDoctorIdForUpdate(appt.getDoctorId())
                .orElseGet(() -> new DoctorRatingSummary(appt.getDoctorId()));
        summary.recordRatingDelta(null, rating);
        summaryRepository.save(summary);
    }

    private void saveHistory(Appointment appt, String oldStatus, String newStatus, Long changedBy, String note) {
        AppointmentStatusHistory h = new AppointmentStatusHistory();
        h.setAppointment(appt);
        h.setOldStatus(oldStatus);
        h.setNewStatus(newStatus);
        h.setChangedBy(changedBy);
        h.setNote(note);
        statusHistoryRepository.save(h);
    }
}
