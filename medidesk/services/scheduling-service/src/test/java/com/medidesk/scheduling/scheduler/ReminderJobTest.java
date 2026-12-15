package com.medidesk.scheduling.scheduler;

import com.medidesk.common.event.AppointmentEvent;
import com.medidesk.common.event.RabbitConstants;
import com.medidesk.scheduling.entity.Appointment;
import com.medidesk.scheduling.enums.AppointmentStatus;
import com.medidesk.scheduling.repository.AppointmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReminderJobTest {

    @Mock
    private AppointmentRepository appointmentRepository;
    @Mock
    private RabbitTemplate rabbitTemplate;

    private ReminderJob reminderJob;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                LocalDateTime.of(2026, 12, 10, 18, 0).toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );
        reminderJob = new ReminderJob(appointmentRepository, rabbitTemplate, clock);
    }

    @Test
    void sendTomorrowReminders_publishesReminderEventsForBookedAndConfirmed() {
        Appointment appt = new Appointment();
        appt.setId(12L);
        appt.setAppointmentNo("APT-261211-REM01");
        appt.setDoctorId(1L);
        appt.setPatientId(20L);
        appt.setSlotStart(LocalDateTime.of(2026, 12, 11, 10, 0));
        appt.setSlotEnd(LocalDateTime.of(2026, 12, 11, 10, 30));
        appt.setStatus(AppointmentStatus.CONFIRMED);
        appt.setFeeSnapshot(new BigDecimal("500.00"));

        LocalDate tomorrow = LocalDate.of(2026, 12, 11);
        when(appointmentRepository.findForReminders(
                tomorrow.atStartOfDay(),
                tomorrow.plusDays(1).atStartOfDay(),
                List.of(AppointmentStatus.BOOKED, AppointmentStatus.CONFIRMED)
        )).thenReturn(List.of(appt));

        reminderJob.sendTomorrowReminders();

        verify(rabbitTemplate).convertAndSend(
                eq(RabbitConstants.EXCHANGE_NAME),
                eq(RabbitConstants.APPOINTMENT_REMINDER),
                any(AppointmentEvent.class)
        );
    }
}
