package com.medidesk.billing.service;

import com.medidesk.billing.dto.response.RevenueReportResponse;
import com.medidesk.billing.entity.Invoice;
import com.medidesk.billing.entity.Payment;
import com.medidesk.billing.enums.InvoiceStatus;
import com.medidesk.billing.enums.PaymentMethod;
import com.medidesk.billing.exception.BusinessValidationException;
import com.medidesk.billing.repository.InvoiceRepository;
import com.medidesk.billing.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BillingReportServiceTest {

    @Mock
    private InvoiceRepository invoiceRepository;
    @Mock
    private PaymentRepository paymentRepository;

    private BillingReportService reportService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                LocalDateTime.of(2026, 12, 11, 10, 0).toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );
        reportService = new BillingReportService(invoiceRepository, paymentRepository, clock);
    }

    @Test
    void getRevenueReport_aggregatesTotalsByStatusMethodAndDay() {
        LocalDate from = LocalDate.of(2026, 12, 10);
        LocalDate to = LocalDate.of(2026, 12, 11);

        Invoice paidInv = new Invoice();
        paidInv.setStatus(InvoiceStatus.PAID);
        paidInv.setTotalAmount(new BigDecimal("525.00"));
        paidInv.setDiscountAmount(new BigDecimal("0.00"));

        Invoice pendingInv = new Invoice();
        pendingInv.setStatus(InvoiceStatus.PENDING);
        pendingInv.setTotalAmount(new BigDecimal("630.00"));
        pendingInv.setDiscountAmount(new BigDecimal("50.00"));

        Payment p1 = payment(new BigDecimal("525.00"), PaymentMethod.UPI, LocalDateTime.of(2026, 12, 11, 11, 0));

        when(invoiceRepository.findAllIssuedInRange(any(), any())).thenReturn(List.of(paidInv, pendingInv));
        when(paymentRepository.findAllPaidInRange(any(), any())).thenReturn(List.of(p1));

        RevenueReportResponse report = reportService.getRevenueReport(from, to);

        assertEquals(2L, report.totalInvoices());
        assertEquals(1L, report.paidInvoices());
        assertEquals(1L, report.pendingInvoices());
        assertEquals(new BigDecimal("1155.00"), report.totalBilledAmount());
        assertEquals(new BigDecimal("525.00"), report.collectedRevenue());
        assertEquals(new BigDecimal("630.00"), report.pendingAmount());
        assertEquals(new BigDecimal("50.00"), report.totalDiscounts());
        assertEquals(new BigDecimal("525.00"), report.revenueByMethod().get(PaymentMethod.UPI));
        assertEquals(2, report.dailyRevenue().size());
        assertEquals(new BigDecimal("525.00"), report.dailyRevenue().get(1).revenue());
    }

    @Test
    void getRevenueReport_fromAfterTo_throwsValidationError() {
        assertThrows(BusinessValidationException.class, () ->
                reportService.getRevenueReport(LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 10))
        );
    }

    @Test
    void exportRevenueReportCsv_formatsTotalsAndDailyRows() {
        LocalDate from = LocalDate.of(2026, 12, 10);
        LocalDate to = LocalDate.of(2026, 12, 11);

        Invoice paidInv = new Invoice();
        paidInv.setStatus(InvoiceStatus.PAID);
        paidInv.setTotalAmount(new BigDecimal("525.00"));
        paidInv.setDiscountAmount(new BigDecimal("0.00"));

        Payment p1 = payment(new BigDecimal("525.00"), PaymentMethod.UPI, LocalDateTime.of(2026, 12, 11, 11, 0));
        when(invoiceRepository.findAllIssuedInRange(any(), any())).thenReturn(List.of(paidInv));
        when(paymentRepository.findAllPaidInRange(any(), any())).thenReturn(List.of(p1));

        BillingReportService.RevenueReportCsv csv = reportService.exportRevenueReportCsv(from, to);
        String text = new String(csv.content(), java.nio.charset.StandardCharsets.UTF_8);

        assertEquals(from, csv.from());
        assertEquals(to, csv.to());
        assertTrue(text.contains("From,To,Total Invoices,Paid Invoices,Pending Invoices,Total Billed (INR)"));
        assertTrue(text.contains("2026-12-10,2026-12-11,1,1,0,525.00,525.00,0.00,0.00,0.00,0.00,525.00"));
        assertTrue(text.contains("Date,Collected Revenue (INR),Payment Count"));
        assertTrue(text.contains("2026-12-11,525.00,1"));
    }

    private Payment payment(BigDecimal amount, PaymentMethod method, LocalDateTime paidAt) {
        Payment p = new Payment();
        p.setAmount(amount);
        p.setMethod(method);
        p.setPaidAt(paidAt);
        return p;
    }
}
