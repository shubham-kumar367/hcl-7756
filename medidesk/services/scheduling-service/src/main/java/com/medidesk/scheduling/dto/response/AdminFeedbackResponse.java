package com.medidesk.scheduling.dto.response;

import com.medidesk.scheduling.enums.FeedbackStatus;

import java.time.LocalDateTime;

public record AdminFeedbackResponse(
        Long id,
        Long appointmentId,
        Long doctorId,
        int rating,
        String comment,
        FeedbackStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
