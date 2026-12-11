package com.medidesk.scheduling.config;

import com.medidesk.scheduling.entity.Appointment;
import com.medidesk.scheduling.entity.AppointmentStatusHistory;
import com.medidesk.scheduling.entity.DoctorAvailability;
import com.medidesk.scheduling.enums.AppointmentStatus;
import com.medidesk.scheduling.repository.AppointmentRepository;
import com.medidesk.scheduling.repository.AvailabilityRepository;
import com.medidesk.scheduling.repository.StatusHistoryRepository;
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
 * Seeds default weekday availability and sample appointments for local demos.
 */
@Component
@ConditionalOnProperty(name = "medidesk.scheduling.seed-enabled", havingValue = "true")
public class SchedulingSeedData implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SchedulingSeedData.class);

    private final AvailabilityRepository availabilityRepository;
    private final AppointmentRepository appointmentRepository;
    private final StatusHistoryRepository statusHistoryRepository;

    public SchedulingSeedData(AvailabilityRepository availabilityRepository,
                              AppointmentRepository appointmentRepository,
                              StatusHistoryRepository statusHistoryRepository) {
        this.availabilityRepository = availabilityRepository;
        this.appointmentRepository = appointmentRepository;
        this.statusHistoryRepository = statusHistoryRepository;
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
            LocalDate tomorrow = today.plusDays(1);

            Appointment completed = new Appointment();
            completed.setAppointmentNo("APT-SEED-0001");
            completed.setDoctorId(1L);
            completed.setPatientId(1L);
            completed.setSlotStart(LocalDateTime.of(today, LocalTime.of(9, 0)));
            completed.setSlotEnd(LocalDateTime.of(today, LocalTime.of(9, 30)));
            completed.setStatus(AppointmentStatus.COMPLETED);
            completed.setReason("Annual health checkup");
            completed.setFeeSnapshot(new BigDecimal("500.00"));
            completed.setBookedBy(5L);
            Appointment savedCompleted = appointmentRepository.save(completed);
            saveHistory(savedCompleted, null, "BOOKED", 5L, "Demo seeded booking");
            saveHistory(savedCompleted, "CHECKED_IN", "COMPLETED", 3L, "Consultation completed");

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

            log.info("Seeded sample appointments in scheduling_db");
        }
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
