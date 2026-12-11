package com.medidesk.notification.service;

import com.medidesk.common.enums.Role;
import com.medidesk.common.event.AppointmentEvent;
import com.medidesk.common.event.InvoicePaidEvent;
import com.medidesk.common.event.RabbitConstants;
import com.medidesk.notification.client.AuthPatientGateway;
import com.medidesk.notification.client.AuthPatientResponse;
import com.medidesk.notification.dto.response.NotificationResponse;
import com.medidesk.notification.entity.Notification;
import com.medidesk.notification.enums.NotificationStatus;
import com.medidesk.notification.repository.NotificationRepository;
import com.medidesk.notification.security.AuthenticatedUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final AuthPatientGateway authPatientGateway;
    private final JavaMailSender mailSender;
    private final Clock clock;
    private final boolean mailEnabled;
    private final String fromAddress;

    public NotificationService(NotificationRepository notificationRepository,
                               AuthPatientGateway authPatientGateway,
                               JavaMailSender mailSender,
                               Clock clock,
                               @Value("${medidesk.notification.mail-enabled:false}") boolean mailEnabled,
                               @Value("${medidesk.notification.from-address:no-reply@medidesk.local}") String fromAddress) {
        this.notificationRepository = notificationRepository;
        this.authPatientGateway = authPatientGateway;
        this.mailSender = mailSender;
        this.clock = clock;
        this.mailEnabled = mailEnabled;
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

        sendAndRecord(event.eventId(), event.patientId(), type, subject, body);
    }

    @Transactional
    public void handleInvoicePaidEvent(InvoicePaidEvent event) {
        if (event == null || event.eventId() == null || event.patientId() == null) {
            throw new IllegalArgumentException("Invalid invoice.paid notification event");
        }
        if (notificationRepository.existsByEventId(event.eventId())) {
            log.info("Duplicate payment notification ignored eventId={}", event.eventId());
            return;
        }

        String subject = "Payment Receipt: " + event.invoiceNo();
        String body = "Payment of INR " + event.amount() + " received for invoice " + event.invoiceNo() + ".";
        sendAndRecord(event.eventId(), event.patientId(), "PAYMENT", subject, body);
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

    private void sendAndRecord(String eventId, Long patientId, String type, String subject, String body) {
        AuthPatientResponse patient = authPatientGateway.getPatient(patientId);

        Notification notification = new Notification();
        notification.setEventId(eventId);
        notification.setRecipientUserId(patient.userId());
        notification.setRecipientEmail(patient.email());
        notification.setType(type);
        notification.setSubject(subject);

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
