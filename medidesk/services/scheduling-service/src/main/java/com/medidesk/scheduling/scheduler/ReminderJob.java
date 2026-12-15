package com.medidesk.scheduling.scheduler;

import com.medidesk.common.event.AppointmentEvent;
import com.medidesk.common.event.RabbitConstants;
import com.medidesk.scheduling.entity.Appointment;
import com.medidesk.scheduling.enums.AppointmentStatus;
import com.medidesk.scheduling.repository.AppointmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Publishes daily appointment.reminder events for next-day BOOKED or CONFIRMED appointments.
 */
@Component
public class ReminderJob {

    private static final Logger log = LoggerFactory.getLogger(ReminderJob.class);

    private final AppointmentRepository appointmentRepository;
    private final RabbitTemplate rabbitTemplate;
    private final Clock clock;

    public ReminderJob(AppointmentRepository appointmentRepository,
                       RabbitTemplate rabbitTemplate,
                       Clock clock) {
        this.appointmentRepository = appointmentRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.clock = clock;
    }

    @Scheduled(cron = "${medidesk.scheduling.reminder-cron:0 0 18 * * *}")
    @Transactional(readOnly = true)
    public void sendTomorrowReminders() {
        LocalDate tomorrow = LocalDate.now(clock).plusDays(1);
        List<Appointment> upcoming = appointmentRepository.findForReminders(
                tomorrow.atStartOfDay(),
                tomorrow.plusDays(1).atStartOfDay(),
                List.of(AppointmentStatus.BOOKED, AppointmentStatus.CONFIRMED)
        );

        for (Appointment appt : upcoming) {
            AppointmentEvent event = new AppointmentEvent(
                    UUID.randomUUID().toString(),
                    LocalDateTime.now(clock),
                    RabbitConstants.APPOINTMENT_REMINDER,
                    appt.getId(),
                    appt.getAppointmentNo(),
                    appt.getPatientId(),
                    appt.getDoctorId(),
                    appt.getSlotStart(),
                    appt.getFeeSnapshot()
            );
            try {
                rabbitTemplate.convertAndSend(RabbitConstants.EXCHANGE_NAME, RabbitConstants.APPOINTMENT_REMINDER, event);
            } catch (AmqpException ex) {
                log.error("Failed publishing reminder for appointmentId={}: {}", appt.getId(), ex.getMessage());
            }
        }
        log.info("Processed {} reminder(s) for date={}", upcoming.size(), tomorrow);
    }
}
