package com.medidesk.scheduling.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

public record CreateAvailabilityRequest(
        @NotNull(message = "Day of week is required (1=Monday .. 7=Sunday)")
        @Min(value = 1, message = "Day of week must be between 1 and 7")
        @Max(value = 7, message = "Day of week must be between 1 and 7")
        Integer dayOfWeek,

        @NotNull(message = "Start time is required")
        LocalTime startTime,

        @NotNull(message = "End time is required")
        LocalTime endTime,

        @NotNull(message = "Slot minutes is required")
        @Min(value = 5, message = "Slot minutes must be at least 5")
        @Max(value = 120, message = "Slot minutes must not exceed 120")
        Integer slotMinutes
) {
}
