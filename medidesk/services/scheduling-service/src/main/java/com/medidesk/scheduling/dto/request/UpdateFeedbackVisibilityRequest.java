package com.medidesk.scheduling.dto.request;

import com.medidesk.scheduling.enums.FeedbackStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateFeedbackVisibilityRequest(
        @NotNull(message = "Visibility status is required")
        FeedbackStatus status
) {
}
