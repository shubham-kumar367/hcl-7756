package com.medidesk.notification.dto.response;

import com.medidesk.notification.enums.NotificationStatus;

import java.time.LocalDateTime;

public record NotificationResponse(
        Long id,
        String eventId,
        Long recipientUserId,
        String recipientEmail,
        String type,
        String subject,
        NotificationStatus status,
        String errorMessage,
        LocalDateTime createdAt,
        LocalDateTime sentAt
) {
}
