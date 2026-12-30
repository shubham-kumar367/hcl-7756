package com.medidesk.scheduling.dto.response;

import java.math.BigDecimal;

public record AdminFeedbackSummaryResponse(
        BigDecimal averageRating,
        long totalCount
) {
}
