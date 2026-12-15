package com.medidesk.scheduling.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record RescheduleAppointmentRequest(
        @NotNull(message = "New slot start time is required")
        LocalDateTime newSlotStart,

        @Size(max = 255, message = "Reason must not exceed 255 characters")
        String reason
) {
}
