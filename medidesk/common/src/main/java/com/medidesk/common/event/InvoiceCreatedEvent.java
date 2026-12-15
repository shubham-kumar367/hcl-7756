package com.medidesk.common.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record InvoiceCreatedEvent(
        String eventId,
        LocalDateTime occurredAt,
        Long invoiceId,
        String invoiceNo,
        Long appointmentId,
        Long patientId,
        Long doctorId,
        BigDecimal amount,
        String patientName,
        boolean resend
) {
    public InvoiceCreatedEvent(
            String eventId,
            LocalDateTime occurredAt,
            Long invoiceId,
            String invoiceNo,
            Long appointmentId,
            Long patientId,
            Long doctorId,
            BigDecimal amount,
            String patientName
    ) {
        this(eventId, occurredAt, invoiceId, invoiceNo, appointmentId,
                patientId, doctorId, amount, patientName, false);
    }
}
