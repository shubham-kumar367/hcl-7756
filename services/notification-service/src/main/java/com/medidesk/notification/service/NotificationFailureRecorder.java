package com.medidesk.notification.service;

import com.medidesk.notification.entity.Notification;
import com.medidesk.notification.enums.NotificationStatus;
import com.medidesk.notification.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persists FAILED notification records in a separate transaction so failure history survives outer rollback/DLQ.
 */
@Service
public class NotificationFailureRecorder {

    private final NotificationRepository notificationRepository;

    public NotificationFailureRecorder(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(String eventId,
                              Long invoiceId,
                              Long recipientUserId,
                              String recipientEmail,
                              String type,
                              String idempotencyKey,
                              String subject,
                              String errorMessage) {
        Notification notification = null;
        if (idempotencyKey != null) {
            notification = notificationRepository.findByIdempotencyKey(idempotencyKey).orElse(null);
        }
        if (notification == null && eventId != null) {
            notification = notificationRepository.findByEventId(eventId).orElse(null);
        }
        if (notification == null) {
            notification = new Notification();
            notification.setEventId(eventId);
            notification.setIdempotencyKey(idempotencyKey);
        }
        notification.setInvoiceId(invoiceId);
        notification.setRecipientUserId(recipientUserId != null ? recipientUserId : 0L);
        notification.setRecipientEmail(recipientEmail != null && !recipientEmail.isBlank()
                ? recipientEmail
                : "unknown@medidesk.local");
        notification.setType(type);
        notification.setSubject(truncate(subject, 150));
        notification.setStatus(NotificationStatus.FAILED);
        notification.setErrorMessage(truncate(errorMessage, 255));
        notificationRepository.save(notification);
    }

    private String truncate(String value, int maxLen) {
        if (value == null) return null;
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}
