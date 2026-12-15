package com.medidesk.notification.service;

import com.medidesk.common.event.AppointmentEvent;
import com.medidesk.common.event.InvoiceCreatedEvent;
import com.medidesk.common.event.InvoicePaidEvent;
import com.medidesk.common.event.RabbitConstants;
import com.medidesk.notification.client.AuthContactResponse;
import com.medidesk.notification.client.AuthPatientGateway;
import com.medidesk.notification.client.AuthPatientResponse;
import com.medidesk.notification.client.BillingPdfGateway;
import com.medidesk.notification.entity.Notification;
import com.medidesk.notification.enums.NotificationStatus;
import com.medidesk.notification.exception.NotificationDeliveryException;
import com.medidesk.notification.repository.NotificationRepository;
import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Properties;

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
    private BillingPdfGateway billingPdfGateway;
    @Mock
    private NotificationFailureRecorder failureRecorder;
    @Mock
    private JavaMailSender mailSender;

    private Clock clock;
    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(
                LocalDateTime.of(2026, 12, 11, 10, 0).toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );
        notificationService = new NotificationService(
                notificationRepository,
                authPatientGateway,
                billingPdfGateway,
                failureRecorder,
                mailSender,
                clock,
                true,
                true,
                true,
                "no-reply@medidesk.local"
        );
    }

    @Test
    void handleAppointmentBooked_savesSentNotificationLog() {
        NotificationService simulatedService = new NotificationService(
                notificationRepository, authPatientGateway, billingPdfGateway, failureRecorder,
                mailSender, clock, false, true, true, "no-reply@medidesk.local"
        );
        AppointmentEvent event = new AppointmentEvent(
                "evt-n1", LocalDateTime.now(), RabbitConstants.APPOINTMENT_BOOKED,
                10L, "APT-261211-AAA111", 1L, 1L, LocalDateTime.of(2026, 12, 12, 10, 0), new BigDecimal("500.00")
        );
        when(notificationRepository.existsByEventId("evt-n1")).thenReturn(false);
        when(authPatientGateway.getPatient(1L))
                .thenReturn(new AuthPatientResponse(1L, 5L, "Rohan Verma", "patient@medidesk.local", true));

        simulatedService.handleAppointmentEvent(RabbitConstants.APPOINTMENT_BOOKED, event);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertEquals("BOOKED", captor.getValue().getType());
        assertEquals(NotificationStatus.SENT, captor.getValue().getStatus());
    }

    @Test
    void handleInvoiceCreated_sendsHtmlAndPdfAttachmentAndEscapesHtml() throws Exception {
        byte[] pdfBytes = "%PDF-1.4\nMediDesk Invoice".getBytes(StandardCharsets.US_ASCII);
        InvoiceCreatedEvent event = new InvoiceCreatedEvent(
                "evt-inv-1", LocalDateTime.now(), 10L, "INV-261214-0001",
                42L, 1L, 1L, new BigDecimal("525.00"), "Rohan <script>alert(1)</script>"
        );
        when(notificationRepository.findByEventId("evt-inv-1")).thenReturn(Optional.empty());
        when(notificationRepository.findByIdempotencyKey("INVOICE_CREATED:10")).thenReturn(Optional.empty());
        when(authPatientGateway.getPatient(1L))
                .thenReturn(new AuthPatientResponse(1L, 5L, "Rohan <script>alert(1)</script>", "patient@medidesk.local", true));
        when(authPatientGateway.getUserContact(5L))
                .thenReturn(new AuthContactResponse(5L, "Rohan <script>alert(1)</script>", "patient@medidesk.local", true));
        when(billingPdfGateway.getInvoicePdf(10L)).thenReturn(pdfBytes);

        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        notificationService.handleInvoiceCreatedEvent(event);
        mimeMessage.saveChanges();

        verify(mailSender, times(1)).send(mimeMessage);
        assertEquals("Your MediDesk invoice INV-261214-0001", mimeMessage.getSubject());

        String attachmentFilename = findAttachmentFilename((Multipart) mimeMessage.getContent());
        assertEquals("invoice-INV-261214-0001.pdf", attachmentFilename);

        String html = extractHtmlContent((Multipart) mimeMessage.getContent());
        assertNotNull(html);
        assertFalse(html.contains("<script>"));
        assertTrue(html.contains("&lt;script&gt;"));

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertEquals("INVOICE_CREATED", captor.getValue().getType());
        assertEquals("INVOICE_CREATED:10", captor.getValue().getIdempotencyKey());
        assertEquals(10L, captor.getValue().getInvoiceId());
        assertEquals(NotificationStatus.SENT, captor.getValue().getStatus());
    }

    @Test
    void handleInvoiceCreated_duplicateIdempotencyKey_sendsNothing() {
        Notification existing = new Notification();
        existing.setId(99L);
        existing.setStatus(NotificationStatus.SENT);
        existing.setIdempotencyKey("INVOICE_CREATED:10");

        InvoiceCreatedEvent duplicate = new InvoiceCreatedEvent(
                "evt-inv-dup-2", LocalDateTime.now(), 10L, "INV-261214-0001",
                42L, 1L, 1L, new BigDecimal("525.00"), "Rohan Verma"
        );
        when(notificationRepository.findByEventId("evt-inv-dup-2")).thenReturn(Optional.empty());
        when(notificationRepository.findByIdempotencyKey("INVOICE_CREATED:10"))
                .thenReturn(Optional.of(existing));

        notificationService.handleInvoiceCreatedEvent(duplicate);

        verify(mailSender, never()).send(any(MimeMessage.class));
        verify(billingPdfGateway, never()).getInvoicePdf(any());
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void handleInvoicePaid_mailServerThrows_recordsFailedAndRethrowsForRetryAndDlq() {
        InvoicePaidEvent event = new InvoicePaidEvent(
                "evt-pay-fail", LocalDateTime.now(), 10L, "INV-261214-0001",
                42L, 1L, 1L, new BigDecimal("525.00")
        );
        when(notificationRepository.findByEventId("evt-pay-fail")).thenReturn(Optional.empty());
        when(notificationRepository.findByIdempotencyKey("INVOICE_PAID:10")).thenReturn(Optional.empty());
        when(authPatientGateway.getPatient(1L))
                .thenReturn(new AuthPatientResponse(1L, 5L, "Rohan Verma", "patient@medidesk.local", true));
        when(authPatientGateway.getUserContact(5L))
                .thenReturn(new AuthContactResponse(5L, "Rohan Verma", "patient@medidesk.local", true));
        when(billingPdfGateway.getInvoicePdf(10L))
                .thenReturn("%PDF-1.4".getBytes(StandardCharsets.US_ASCII));
        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
        doThrow(new MailSendException("SMTP server down")).when(mailSender).send(mimeMessage);

        assertThrows(NotificationDeliveryException.class, () ->
                notificationService.handleInvoicePaidEvent(event)
        );

        verify(failureRecorder).recordFailure(
                eq("evt-pay-fail"),
                eq(10L),
                eq(5L),
                eq("patient@medidesk.local"),
                eq("INVOICE_PAID"),
                eq("INVOICE_PAID:10"),
                eq("Your MediDesk payment receipt INV-261214-0001"),
                contains("SMTP server down")
        );
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void handleInvoiceCreated_disabledByToggle_skipsSending() {
        NotificationService disabledService = new NotificationService(
                notificationRepository, authPatientGateway, billingPdfGateway, failureRecorder,
                mailSender, clock, true, false, true, "no-reply@medidesk.local"
        );
        InvoiceCreatedEvent event = new InvoiceCreatedEvent(
                "evt-off", LocalDateTime.now(), 10L, "INV-1", 42L, 1L, 1L, new BigDecimal("500.00"), "Rohan"
        );

        disabledService.handleInvoiceCreatedEvent(event);

        verify(mailSender, never()).send(any(MimeMessage.class));
        verify(notificationRepository, never()).save(any());
    }

    private String findAttachmentFilename(Multipart multipart) throws Exception {
        for (int i = 0; i < multipart.getCount(); i++) {
            BodyPart part = multipart.getBodyPart(i);
            if (part.getFileName() != null) {
                return part.getFileName();
            }
            if (part.getContent() instanceof Multipart nested) {
                String found = findAttachmentFilename(nested);
                if (found != null) return found;
            }
        }
        return null;
    }

    private String extractHtmlContent(Multipart multipart) throws Exception {
        for (int i = 0; i < multipart.getCount(); i++) {
            BodyPart part = multipart.getBodyPart(i);
            if (part.isMimeType("text/html") && part.getContent() instanceof String s) {
                return s;
            }
            if (part.getContent() instanceof Multipart nested) {
                String found = extractHtmlContent(nested);
                if (found != null) return found;
            }
        }
        return null;
    }
}
