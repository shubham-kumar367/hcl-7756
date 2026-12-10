package com.medidesk.scheduling.config;

import com.medidesk.scheduling.entity.DoctorAvailability;
import com.medidesk.scheduling.repository.AvailabilityRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.List;

/**
 * Seeds default weekday availability for the two demo doctors on first startup.
 */
@Component
@ConditionalOnProperty(name = "medidesk.scheduling.seed-enabled", havingValue = "true")
public class SchedulingSeedData implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SchedulingSeedData.class);

    private final AvailabilityRepository availabilityRepository;

    public SchedulingSeedData(AvailabilityRepository availabilityRepository) {
        this.availabilityRepository = availabilityRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (availabilityRepository.count() > 0) {
            return;
        }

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
}
