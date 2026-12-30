package com.medidesk.scheduling.dto.response;

import java.time.LocalDateTime;

public record PublicFeedbackResponse(
        Long id,
        int rating,
        String comment,
        String authorLabel,
        LocalDateTime createdAt
) {
}
