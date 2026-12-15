package com.medidesk.scheduling.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateLeaveRequest(
        @NotNull(message = "Leave date is required")
        LocalDate leaveDate,

        @Size(max = 150, message = "Reason must not exceed 150 characters")
        String reason
) {
}
