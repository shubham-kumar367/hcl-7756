package com.medidesk.billing.service;

import com.medidesk.billing.dto.response.RevenueReportResponse;
import com.medidesk.billing.entity.Invoice;
import com.medidesk.billing.entity.Payment;
import com.medidesk.billing.enums.InvoiceStatus;
import com.medidesk.billing.enums.PaymentMethod;
import com.medidesk.billing.exception.BusinessValidationException;
import com.medidesk.billing.repository.InvoiceRepository;
import com.medidesk.billing.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class BillingReportService {

    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final Clock clock;

    public BillingReportService(InvoiceRepository invoiceRepository,
                                PaymentRepository paymentRepository,
                                Clock clock) {
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public RevenueReportResponse getRevenueReport(LocalDate from, LocalDate to) {
        LocalDate effectiveTo = to != null ? to : LocalDate.now(clock);
        LocalDate effectiveFrom = from != null ? from : effectiveTo.minusDays(6);

        if (effectiveFrom.isAfter(effectiveTo)) {
            throw new BusinessValidationException("'from' date must not be after 'to' date");
        }

        LocalDateTime rangeStart = effectiveFrom.atStartOfDay();
        LocalDateTime rangeEnd = effectiveTo.plusDays(1).atStartOfDay();

        List<Invoice> invoices = invoiceRepository.findAllIssuedInRange(rangeStart, rangeEnd);
        List<Payment> payments = paymentRepository.findAllPaidInRange(rangeStart, rangeEnd);

        long paidInvoices = invoices.stream().filter(i -> i.getStatus() == InvoiceStatus.PAID).count();
        long pendingInvoices = invoices.stream().filter(i -> i.getStatus() == InvoiceStatus.PENDING).count();

        BigDecimal totalBilled = invoices.stream()
                .filter(i -> i.getStatus() != InvoiceStatus.CANCELLED && i.getStatus() != InvoiceStatus.REFUNDED)
                .map(Invoice::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal pendingAmount = invoices.stream()
                .filter(i -> i.getStatus() == InvoiceStatus.PENDING)
                .map(Invoice::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalDiscounts = invoices.stream()
                .map(Invoice::getDiscountAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal collectedRevenue = payments.stream()
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        Map<PaymentMethod, BigDecimal> byMethod = new EnumMap<>(PaymentMethod.class);
        for (PaymentMethod method : PaymentMethod.values()) {
            byMethod.put(method, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        }
        for (Payment p : payments) {
            byMethod.merge(p.getMethod(), p.getAmount(), (a, b) -> a.add(b).setScale(2, RoundingMode.HALF_UP));
        }

        Map<LocalDate, List<Payment>> paymentsByDay = payments.stream()
                .collect(Collectors.groupingBy(p -> p.getPaidAt().toLocalDate()));

        List<RevenueReportResponse.DailyRevenuePoint> daily = new ArrayList<>();
        for (LocalDate day = effectiveFrom; !day.isAfter(effectiveTo); day = day.plusDays(1)) {
            List<Payment> dayPayments = paymentsByDay.getOrDefault(day, List.of());
            BigDecimal dayRev = dayPayments.stream()
                    .map(Payment::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(2, RoundingMode.HALF_UP);
            daily.add(new RevenueReportResponse.DailyRevenuePoint(day, dayRev, dayPayments.size()));
        }

        return new RevenueReportResponse(
                effectiveFrom,
                effectiveTo,
                invoices.size(),
                paidInvoices,
                pendingInvoices,
                totalBilled,
                collectedRevenue,
                pendingAmount,
                totalDiscounts,
                byMethod,
                daily
        );
    }

    @Transactional(readOnly = true)
    public RevenueReportCsv exportRevenueReportCsv(LocalDate from, LocalDate to) {
        RevenueReportResponse report = getRevenueReport(from, to);
        StringBuilder csv = new StringBuilder();
        csv.append("From,To,Total Invoices,Paid Invoices,Pending Invoices,Total Billed (INR),")
                .append("Collected Revenue (INR),Pending Amount (INR),Total Discounts (INR),CASH (INR),CARD (INR),UPI (INR)\n");
        csv.append(report.from()).append(',')
                .append(report.to()).append(',')
                .append(report.totalInvoices()).append(',')
                .append(report.paidInvoices()).append(',')
                .append(report.pendingInvoices()).append(',')
                .append(formatMoney(report.totalBilledAmount())).append(',')
                .append(formatMoney(report.collectedRevenue())).append(',')
                .append(formatMoney(report.pendingAmount())).append(',')
                .append(formatMoney(report.totalDiscounts())).append(',')
                .append(formatMoney(report.revenueByMethod().getOrDefault(PaymentMethod.CASH, BigDecimal.ZERO))).append(',')
                .append(formatMoney(report.revenueByMethod().getOrDefault(PaymentMethod.CARD, BigDecimal.ZERO))).append(',')
                .append(formatMoney(report.revenueByMethod().getOrDefault(PaymentMethod.UPI, BigDecimal.ZERO)))
                .append('\n');

        csv.append('\n');
        csv.append("Date,Collected Revenue (INR),Payment Count\n");
        for (RevenueReportResponse.DailyRevenuePoint point : report.dailyRevenue()) {
            csv.append(point.date()).append(',')
                    .append(formatMoney(point.revenue())).append(',')
                    .append(point.paymentCount())
                    .append('\n');
        }
        return new RevenueReportCsv(report.from(), report.to(), csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private String formatMoney(BigDecimal value) {
        return (value != null ? value : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    public record RevenueReportCsv(LocalDate from, LocalDate to, byte[] content) {
    }
}
