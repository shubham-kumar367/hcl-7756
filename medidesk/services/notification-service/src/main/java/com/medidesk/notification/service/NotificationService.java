package com.medidesk.notification.service;

import com.medidesk.common.enums.Role;
import com.medidesk.common.event.AppointmentEvent;
import com.medidesk.common.event.InvoiceCreatedEvent;
import com.medidesk.common.event.InvoicePaidEvent;
import com.medidesk.common.event.RabbitConstants;
import com.medidesk.notification.client.AuthContactResponse;
import com.medidesk.notification.client.AuthPatientGateway;
import com.medidesk.notification.client.AuthPatientResponse;
import com.medidesk.notification.client.BillingPdfGateway;
import com.medidesk.notification.dto.response.NotificationResponse;
import com.medidesk.notification.entity.Notification;
import com.medidesk.notification.enums.NotificationStatus;
import com.medidesk.notification.exception.NotificationDeliveryException;
import com.medidesk.notification.repository.NotificationRepository;
import com.medidesk.notification.security.AuthenticatedUser;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final AuthPatientGateway authPatientGateway;
    private final BillingPdfGateway billingPdfGateway;
    private final NotificationFailureRecorder failureRecorder;
    private final JavaMailSender mailSender;
    private final Clock clock;
    private final boolean mailEnabled;
    private final boolean invoiceCreatedEmailEnabled;
    private final boolean invoicePaidEmailEnabled;
    private final String fromAddress;

    public NotificationService(NotificationRepository notificationRepository,
                               AuthPatientGateway authPatientGateway,
                               BillingPdfGateway billingPdfGateway,
                               NotificationFailureRecorder failureRecorder,
                               JavaMailSender mailSender,
                               Clock clock,
                               @Value("${medidesk.notification.mail-enabled:false}") boolean mailEnabled,
                               @Value("${medidesk.notification.invoice-created-email-enabled:true}") boolean invoiceCreatedEmailEnabled,
                               @Value("${medidesk.notification.invoice-paid-email-enabled:true}") boolean invoicePaidEmailEnabled,
                               @Value("${medidesk.notification.from-address:no-reply@medidesk.local}") String fromAddress) {
        this.notificationRepository = notificationRepository;
        this.authPatientGateway = authPatientGateway;
        this.billingPdfGateway = billingPdfGateway;
        this.failureRecorder = failureRecorder;
        this.mailSender = mailSender;
        this.clock = clock;
        this.mailEnabled = mailEnabled;
        this.invoiceCreatedEmailEnabled = invoiceCreatedEmailEnabled;
        this.invoicePaidEmailEnabled = invoicePaidEmailEnabled;
        this.fromAddress = fromAddress;
    }

    @Transactional
    public void handleAppointmentEvent(String routingKey, AppointmentEvent event) {
        if (event == null || event.eventId() == null || event.patientId() == null) {
            throw new IllegalArgumentException("Invalid appointment notification event");
        }
        if (notificationRepository.existsByEventId(event.eventId())) {
            log.info("Duplicate notification ignored eventId={}", event.eventId());
            return;
        }

        String type;
        String subject;
        String body;
        switch (routingKey) {
            case RabbitConstants.APPOINTMENT_BOOKED -> {
                type = "BOOKED";
                subject = "Appointment Confirmed: " + event.appointmentNo();
                body = "Your appointment " + event.appointmentNo() + " is booked for " + event.slotStart() + ".";
            }
            case RabbitConstants.APPOINTMENT_CANCELLED -> {
                type = "CANCELLED";
                subject = "Appointment Cancelled: " + event.appointmentNo();
                body = "Your appointment " + event.appointmentNo() + " scheduled for " + event.slotStart() + " was cancelled.";
            }
            case RabbitConstants.APPOINTMENT_REMINDER -> {
                type = "REMINDER";
                subject = "Appointment Reminder: " + event.appointmentNo();
                body = "Reminder: you have an appointment (" + event.appointmentNo() + ") tomorrow at " + event.slotStart() + ".";
            }
            default -> {
                log.debug("Ignoring unhandled routingKey={}", routingKey);
                return;
            }
        }

        sendAppointmentTextAndRecord(event.eventId(), event.patientId(), type, subject, body);
    }

    @Transactional
    public void handleInvoiceCreatedEvent(InvoiceCreatedEvent event) {
        if (event == null || event.eventId() == null || event.invoiceId() == null
                || event.invoiceNo() == null || event.patientId() == null || event.amount() == null) {
            throw new IllegalArgumentException("Invalid invoice.created notification event");
        }
        if (!invoiceCreatedEmailEnabled) {
            log.info("Invoice generated email is disabled by config; skipping invoiceId={}", event.invoiceId());
            return;
        }

        String type = "INVOICE_CREATED";
        String idempotencyKey = event.resend()
                ? "RESEND:" + event.invoiceId() + ":" + event.eventId()
                : type + ":" + event.invoiceId();
        String subject = "Your MediDesk invoice " + event.invoiceNo();

        sendInvoiceEmailWithPdf(
                event.eventId(),
                idempotencyKey,
                type,
                event.invoiceId(),
                event.invoiceNo(),
                event.patientId(),
                event.amount(),
                "PENDING",
                subject,
                "A new invoice has been generated for your clinic visit."
        );
    }

    @Transactional
    public void handleInvoicePaidEvent(InvoicePaidEvent event) {
        if (event == null || event.eventId() == null || event.invoiceId() == null
                || event.invoiceNo() == null || event.patientId() == null || event.amount() == null) {
            throw new IllegalArgumentException("Invalid invoice.paid notification event");
        }
        if (!invoicePaidEmailEnabled) {
            log.info("Payment receipt email is disabled by config; skipping invoiceId={}", event.invoiceId());
            return;
        }

        String type = "INVOICE_PAID";
        String idempotencyKey = event.resend()
                ? "RESEND:" + event.invoiceId() + ":" + event.eventId()
                : type + ":" + event.invoiceId();
        String subject = "Your MediDesk payment receipt " + event.invoiceNo();

        sendInvoiceEmailWithPdf(
                event.eventId(),
                idempotencyKey,
                type,
                event.invoiceId(),
                event.invoiceNo(),
                event.patientId(),
                event.amount(),
                "PAID",
                subject,
                "Thank you for your payment. Your receipt is attached as a PDF."
        );
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> listNotifications(Pageable pageable, AuthenticatedUser actor) {
        if (actor.role() == Role.ADMIN || actor.role() == Role.RECEPTIONIST) {
            return notificationRepository.findAll(pageable).map(this::toResponse);
        }
        return notificationRepository
                .findByRecipientUserIdOrderByCreatedAtDesc(actor.userId(), pageable)
                .map(this::toResponse);
    }

    private void sendInvoiceEmailWithPdf(String eventId,
                                         String idempotencyKey,
                                         String type,
                                         Long invoiceId,
                                         String invoiceNo,
                                         Long patientId,
                                         BigDecimal amount,
                                         String statusLabel,
                                         String subject,
                                         String introSentence) {
        Optional<Notification> byEvent = notificationRepository.findByEventId(eventId);
        if (byEvent.isPresent() && byEvent.get().getStatus() == NotificationStatus.SENT) {
            log.info("Duplicate event ignored eventId={}", eventId);
            return;
        }
        Optional<Notification> byKey = notificationRepository.findByIdempotencyKey(idempotencyKey);
        if (byKey.isPresent() && byKey.get().getStatus() == NotificationStatus.SENT) {
            log.info("Duplicate notification ignored idempotencyKey={}", idempotencyKey);
            return;
        }

        Long recipientUserId = null;
        String recipientEmail = null;
        String patientName = "Patient";
        byte[] pdfBytes;

        try {
            AuthPatientResponse patient = authPatientGateway.getPatient(patientId);
            recipientUserId = patient.userId();
            AuthContactResponse contact = authPatientGateway.getUserContact(patient.userId());
            recipientEmail = contact.email();
            if (contact.fullName() != null && !contact.fullName().isBlank()) {
                patientName = contact.fullName();
            }
            pdfBytes = billingPdfGateway.getInvoicePdf(invoiceId);
        } catch (RuntimeException ex) {
            failureRecorder.recordFailure(eventId, invoiceId, recipientUserId, recipientEmail,
                    type, idempotencyKey, subject, ex.getMessage());
            throw ex;
        }

        String formattedAmount = "INR " + amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
        String plainText = buildPlainInvoiceText(patientName, introSentence, invoiceNo, formattedAmount, statusLabel);
        String htmlBody = buildHtmlInvoiceBody(patientName, introSentence, invoiceNo, formattedAmount, statusLabel);
        String attachmentName = "invoice-" + invoiceNo + ".pdf";

        Notification notification = byKey.or(() -> byEvent).orElseGet(Notification::new);
        notification.setEventId(eventId);
        notification.setInvoiceId(invoiceId);
        notification.setRecipientUserId(recipientUserId);
        notification.setRecipientEmail(recipientEmail);
        notification.setType(type);
        notification.setIdempotencyKey(idempotencyKey);
        notification.setSubject(truncate(subject, 150));

        if (mailEnabled) {
            try {
                MimeMessage mimeMessage = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
                helper.setFrom(fromAddress);
                helper.setTo(recipientEmail);
                helper.setSubject(subject);
                helper.setText(plainText, htmlBody);
                helper.addAttachment(attachmentName, new ByteArrayResource(pdfBytes), "application/pdf");
                mailSender.send(mimeMessage);

                notification.setStatus(NotificationStatus.SENT);
                notification.setErrorMessage(null);
                notification.setSentAt(LocalDateTime.now(clock));
            } catch (MailException | MessagingException ex) {
                log.warn("SMTP send failed for eventId={} invoiceId={} email={}: {}",
                        eventId, invoiceId, recipientEmail, ex.getMessage());
                failureRecorder.recordFailure(eventId, invoiceId, recipientUserId, recipientEmail,
                        type, idempotencyKey, subject, ex.getMessage());
                throw new NotificationDeliveryException("Failed sending invoice email to " + recipientEmail, ex);
            }
        } else {
            log.info("[DEV MAIL] to={} type={} subject='{}' attachment='{}' ({} bytes)",
                    recipientEmail, type, subject, attachmentName, pdfBytes.length);
            notification.setStatus(NotificationStatus.SENT);
            notification.setErrorMessage(null);
            notification.setSentAt(LocalDateTime.now(clock));
        }

        notificationRepository.save(notification);
    }

    private void sendAppointmentTextAndRecord(String eventId,
                                              Long patientId,
                                              String type,
                                              String subject,
                                              String body) {
        AuthPatientResponse patient = authPatientGateway.getPatient(patientId);

        Notification notification = new Notification();
        notification.setEventId(eventId);
        notification.setRecipientUserId(patient.userId());
        notification.setRecipientEmail(patient.email());
        notification.setType(type);
        notification.setSubject(truncate(subject, 150));

        if (mailEnabled) {
            try {
                SimpleMailMessage msg = new SimpleMailMessage();
                msg.setFrom(fromAddress);
                msg.setTo(patient.email());
                msg.setSubject(subject);
                msg.setText("Hello " + patient.fullName() + ",\n\n" + body + "\n\n- MediDesk Clinic");
                mailSender.send(msg);
                notification.setStatus(NotificationStatus.SENT);
                notification.setSentAt(LocalDateTime.now(clock));
            } catch (MailException ex) {
                log.warn("SMTP send failed for eventId={} email={}: {}", eventId, patient.email(), ex.getMessage());
                notification.setStatus(NotificationStatus.FAILED);
                notification.setErrorMessage(truncate(ex.getMessage(), 255));
            }
        } else {
            log.info("[DEV MAIL] to={} type={} subject='{}' body='{}'",
                    patient.email(), type, subject, body);
            notification.setStatus(NotificationStatus.SENT);
            notification.setSentAt(LocalDateTime.now(clock));
        }

        notificationRepository.save(notification);
    }

    private String buildPlainInvoiceText(String patientName,
                                         String introSentence,
                                         String invoiceNo,
                                         String formattedAmount,
                                         String statusLabel) {
        return "Hello " + patientName + ",\n\n"
                + introSentence + "\n\n"
                + "Invoice Number: " + invoiceNo + "\n"
                + "Amount: " + formattedAmount + "\n"
                + "Status: " + statusLabel + "\n\n"
                + "Your PDF invoice is attached.\n\n"
                + "System-generated invoice. Demo data only.\n"
                + "- MediDesk Clinic";
    }

    private String buildHtmlInvoiceBody(String patientName,
                                        String introSentence,
                                        String invoiceNo,
                                        String formattedAmount,
                                        String statusLabel) {
        String safeName = HtmlUtils.htmlEscape(patientName);
        String safeIntro = HtmlUtils.htmlEscape(introSentence);
        String safeInvoiceNo = HtmlUtils.htmlEscape(invoiceNo);
        String safeAmount = HtmlUtils.htmlEscape(formattedAmount);
        String safeStatus = HtmlUtils.htmlEscape(statusLabel);

        return """
                <!DOCTYPE html>
                <html lang="en">
                <body style="font-family: Arial, sans-serif; color: #0f172a; line-height: 1.5;">
                  <div style="max-width: 560px; margin: 0 auto; padding: 20px; border: 1px solid #cbd5e1; border-radius: 8px;">
                    <h2 style="margin-top: 0; color: #0f766e;">MediDesk Clinic</h2>
                    <p>Hello %s,</p>
                    <p>%s</p>
                    <table style="width: 100%%; border-collapse: collapse; margin: 16px 0;">
                      <tr>
                        <td style="padding: 8px; border: 1px solid #e2e8f0; background: #f8fafc;"><strong>Invoice Number</strong></td>
                        <td style="padding: 8px; border: 1px solid #e2e8f0;">%s</td>
                      </tr>
                      <tr>
                        <td style="padding: 8px; border: 1px solid #e2e8f0; background: #f8fafc;"><strong>Amount</strong></td>
                        <td style="padding: 8px; border: 1px solid #e2e8f0;">%s</td>
                      </tr>
                      <tr>
                        <td style="padding: 8px; border: 1px solid #e2e8f0; background: #f8fafc;"><strong>Status</strong></td>
                        <td style="padding: 8px; border: 1px solid #e2e8f0;">%s</td>
                      </tr>
                    </table>
                    <p>Please find your PDF copy attached to this email.</p>
                    <p style="font-size: 12px; color: #64748b; margin-bottom: 0;">System-generated invoice. Demo data only.</p>
                  </div>
                </body>
                </html>
                """.formatted(safeName, safeIntro, safeInvoiceNo, safeAmount, safeStatus);
    }

    private NotificationResponse toResponse(Notification n) {
        return new NotificationResponse(
                n.getId(),
                n.getEventId(),
                n.getRecipientUserId(),
                n.getRecipientEmail(),
                n.getType(),
                n.getSubject(),
                n.getStatus(),
                n.getErrorMessage(),
                n.getCreatedAt(),
                n.getSentAt()
        );
    }

    private String truncate(String value, int maxLen) {
        if (value == null) return null;
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}
