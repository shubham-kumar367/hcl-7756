package com.medidesk.scheduling.dto.response;

import java.time.LocalDateTime;

public record SlotResponse(
        Long doctorId,
        LocalDateTime slotStart,
        LocalDateTime slotEnd,
        int durationMinutes,
        boolean available
) {
}
