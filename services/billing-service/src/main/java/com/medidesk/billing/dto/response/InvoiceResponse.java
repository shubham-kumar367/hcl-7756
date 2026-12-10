package com.medidesk.billing.dto.response;

import com.medidesk.billing.enums.InvoiceStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record InvoiceResponse(
        Long id,
        String invoiceNo,
        Long appointmentId,
        Long patientId,
        Long doctorId,
        BigDecimal consultationFee,
        BigDecimal discountAmount,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        InvoiceStatus status,
        Long discountApprovedBy,
        LocalDateTime issuedAt,
        Integer version,
        List<PaymentResponse> payments
) {
}
