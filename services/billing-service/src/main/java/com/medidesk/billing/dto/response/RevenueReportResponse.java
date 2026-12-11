package com.medidesk.billing.dto.response;

import com.medidesk.billing.enums.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record RevenueReportResponse(
        LocalDate from,
        LocalDate to,
        long totalInvoices,
        long paidInvoices,
        long pendingInvoices,
        BigDecimal totalBilledAmount,
        BigDecimal collectedRevenue,
        BigDecimal pendingAmount,
        BigDecimal totalDiscounts,
        Map<PaymentMethod, BigDecimal> revenueByMethod,
        List<DailyRevenuePoint> dailyRevenue
) {
    public record DailyRevenuePoint(
            LocalDate date,
            BigDecimal revenue,
            long paymentCount
    ) {
    }
}
