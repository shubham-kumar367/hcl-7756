package com.medidesk.common.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record InvoicePaidEvent(
        String eventId,
        LocalDateTime occurredAt,
        Long invoiceId,
        String invoiceNo,
        Long appointmentId,
        Long patientId,
        Long doctorId,
        BigDecimal amount
) {
}
