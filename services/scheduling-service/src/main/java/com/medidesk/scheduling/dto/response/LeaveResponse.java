package com.medidesk.scheduling.dto.response;

import java.time.LocalDate;

public record LeaveResponse(
        Long id,
        Long doctorId,
        LocalDate leaveDate,
        String reason
) {
}
