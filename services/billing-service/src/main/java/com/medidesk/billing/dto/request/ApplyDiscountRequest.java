package com.medidesk.billing.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record ApplyDiscountRequest(
        @NotNull(message = "Discount amount is required")
        @DecimalMin(value = "0.00", message = "Discount amount cannot be negative")
        BigDecimal discountAmount
) {
}
