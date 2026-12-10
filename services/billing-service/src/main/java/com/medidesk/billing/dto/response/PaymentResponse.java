package com.medidesk.billing.dto.response;

import com.medidesk.billing.enums.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentResponse(
        Long id,
        Long invoiceId,
        BigDecimal amount,
        PaymentMethod method,
        String transactionRef,
        Long receivedBy,
        LocalDateTime paidAt
) {
}
