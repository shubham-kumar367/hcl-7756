package com.medidesk.scheduling.dto.response;

import java.time.LocalTime;

public record AvailabilityResponse(
        Long id,
        Long doctorId,
        int dayOfWeek,
        LocalTime startTime,
        LocalTime endTime,
        int slotMinutes
) {
}
