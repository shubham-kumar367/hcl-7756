package com.medidesk.notification.service;

import com.medidesk.common.event.AppointmentEvent;
import com.medidesk.common.event.InvoicePaidEvent;
import com.medidesk.common.event.RabbitConstants;
import com.medidesk.notification.client.AuthPatientGateway;
import com.medidesk.notification.client.AuthPatientResponse;
import com.medidesk.notification.entity.Notification;
import com.medidesk.notification.enums.NotificationStatus;
import com.medidesk.notification.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private AuthPatientGateway authPatientGateway;
    @Mock
    private JavaMailSender mailSender;

    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                LocalDateTime.of(2026, 12, 11, 10, 0).toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );
        notificationService = new NotificationService(
                notificationRepository, authPatientGateway, mailSender, clock, false, "no-reply@medidesk.local"
        );
    }

    @Test
    void handleAppointmentBooked_savesSentNotificationLog() {
        AppointmentEvent event = new AppointmentEvent(
                "evt-n1", LocalDateTime.now(), RabbitConstants.APPOINTMENT_BOOKED,
                10L, "APT-261211-AAA111", 1L, 1L, LocalDateTime.of(2026, 12, 12, 10, 0), new BigDecimal("500.00")
        );
        when(notificationRepository.existsByEventId("evt-n1")).thenReturn(false);
        when(authPatientGateway.getPatient(1L))
                .thenReturn(new AuthPatientResponse(1L, 5L, "Rohan Verma", "patient@medidesk.local", true));

        notificationService.handleAppointmentEvent(RabbitConstants.APPOINTMENT_BOOKED, event);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        Notification saved = captor.getValue();
        assertEquals("BOOKED", saved.getType());
        assertEquals("patient@medidesk.local", saved.getRecipientEmail());
        assertEquals(NotificationStatus.SENT, saved.getStatus());
    }

    @Test
    void handleDuplicateEvent_isIgnored() {
        AppointmentEvent event = new AppointmentEvent(
                "evt-dup", LocalDateTime.now(), RabbitConstants.APPOINTMENT_REMINDER,
                10L, "APT-1", 1L, 1L, LocalDateTime.now(), new BigDecimal("500.00")
        );
        when(notificationRepository.existsByEventId("evt-dup")).thenReturn(true);

        notificationService.handleAppointmentEvent(RabbitConstants.APPOINTMENT_REMINDER, event);

        verify(notificationRepository, never()).save(any());
    }

    @Test
    void handleInvoicePaid_savesPaymentNotification() {
        InvoicePaidEvent event = new InvoicePaidEvent(
                "evt-pay-1", LocalDateTime.now(), 5L, "INV-261211-PAY01", 10L, 1L, 1L, new BigDecimal("525.00")
        );
        when(notificationRepository.existsByEventId("evt-pay-1")).thenReturn(false);
        when(authPatientGateway.getPatient(1L))
                .thenReturn(new AuthPatientResponse(1L, 5L, "Rohan Verma", "patient@medidesk.local", true));

        notificationService.handleInvoicePaidEvent(event);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertEquals("PAYMENT", captor.getValue().getType());
        assertEquals(NotificationStatus.SENT, captor.getValue().getStatus());
    }
}
