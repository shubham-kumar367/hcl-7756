package com.medidesk.scheduling.dto.response;

import com.medidesk.scheduling.enums.AppointmentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AppointmentResponse(
        Long id,
        String appointmentNo,
        Long doctorId,
        Long patientId,
        LocalDateTime slotStart,
        LocalDateTime slotEnd,
        AppointmentStatus status,
        String reason,
        BigDecimal feeSnapshot,
        Long bookedBy,
        Integer version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
