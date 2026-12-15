package com.medidesk.common.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AppointmentEvent(
        String eventId,
        LocalDateTime occurredAt,
        String eventType,
        Long appointmentId,
        String appointmentNo,
        Long patientId,
        Long doctorId,
        LocalDateTime slotStart,
        BigDecimal amount,
        String patientName,
        String doctorName,
        String specialization
) {
    public AppointmentEvent(
            String eventId,
            LocalDateTime occurredAt,
            String eventType,
            Long appointmentId,
            String appointmentNo,
            Long patientId,
            Long doctorId,
            LocalDateTime slotStart,
            BigDecimal amount
    ) {
        this(eventId, occurredAt, eventType, appointmentId, appointmentNo,
                patientId, doctorId, slotStart, amount, null, null, null);
    }
}
