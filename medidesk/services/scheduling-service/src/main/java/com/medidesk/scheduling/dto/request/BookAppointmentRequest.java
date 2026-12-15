package com.medidesk.scheduling.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record BookAppointmentRequest(
        @NotNull(message = "Doctor ID is required")
        Long doctorId,

        Long patientId,

        @NotNull(message = "Slot start time is required")
        LocalDateTime slotStart,

        @Size(max = 255, message = "Reason must not exceed 255 characters")
        String reason
) {
}
