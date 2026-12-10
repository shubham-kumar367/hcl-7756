package com.medidesk.scheduling.dto.response;

import java.time.LocalDateTime;

public record StatusHistoryResponse(
        Long id,
        Long appointmentId,
        String oldStatus,
        String newStatus,
        Long changedBy,
        String note,
        LocalDateTime changedAt
) {
}
