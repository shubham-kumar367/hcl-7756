package com.medidesk.scheduling.dto.response;

import com.medidesk.scheduling.enums.FeedbackStatus;

import java.time.LocalDateTime;

public record FeedbackResponse(
        Long id,
        Long appointmentId,
        Long doctorId,
        int rating,
        String comment,
        FeedbackStatus status,
        boolean canEdit,
        boolean canDelete,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
