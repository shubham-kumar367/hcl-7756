package com.medidesk.scheduling.dto.request;

import com.medidesk.scheduling.enums.AppointmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChangeStatusRequest(
        @NotNull(message = "Target status is required")
        AppointmentStatus status,

        @Size(max = 255, message = "Note must not exceed 255 characters")
        String note
) {
}
