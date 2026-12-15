package com.medidesk.billing.service;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.medidesk.billing.entity.Invoice;
import com.medidesk.billing.entity.Payment;
import com.medidesk.billing.enums.InvoiceStatus;
import com.medidesk.billing.enums.PaymentMethod;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InvoicePdfServiceTest {

    private final InvoicePdfService pdfService = new InvoicePdfService();

    @Test
    void generatePdf_paidInvoice_containsDetailsPaymentAndFooter() throws Exception {
        Invoice invoice = new Invoice();
        invoice.setId(1L);
        invoice.setInvoiceNo("INV-261214-PAID01");
        invoice.setAppointmentId(10L);
        invoice.setPatientId(20L);
        invoice.setDoctorId(1L);
        invoice.setPatientName("Rohan Verma");
        invoice.setDoctorName("Dr. Vikram Sharma");
        invoice.setSpecialization("General Medicine");
        invoice.setAppointmentNo("APT-261214-0001");
        invoice.setSlotStart(LocalDateTime.of(2026, 12, 14, 10, 30));
        invoice.setConsultationFee(new BigDecimal("500.00"));
        invoice.setDiscountAmount(new BigDecimal("50.00"));
        invoice.setTaxAmount(new BigDecimal("22.50"));
        invoice.setTotalAmount(new BigDecimal("472.50"));
        invoice.setStatus(InvoiceStatus.PAID);
        invoice.setIssuedAt(LocalDateTime.of(2026, 12, 14, 11, 0));

        Payment payment = new Payment();
        payment.setInvoice(invoice);
        payment.setAmount(new BigDecimal("472.50"));
        payment.setMethod(PaymentMethod.UPI);
        payment.setTransactionRef("UPI-REF-7788");
        payment.setPaidAt(LocalDateTime.of(2026, 12, 14, 11, 5));

        byte[] bytes = pdfService.generatePdf(invoice, List.of(payment));

        assertNotNull(bytes);
        assertTrue(bytes.length > 500);
        assertTrue(new String(bytes, 0, 4, StandardCharsets.US_ASCII).startsWith("%PDF"));

        String text = extractText(bytes);
        assertTrue(text.contains("MediDesk Clinic"));
        assertTrue(text.contains("INV-261214-PAID01"));
        assertTrue(text.contains("PAID"));
        assertTrue(text.contains("Rohan Verma"));
        assertTrue(text.contains("Dr. Vikram Sharma"));
        assertTrue(text.contains("General Medicine"));
        assertTrue(text.contains("APT-261214-0001"));
        assertTrue(text.contains("INR 472.50"));
        assertTrue(text.contains("UPI"));
        assertTrue(text.contains("UPI-REF-7788"));
        assertTrue(text.contains("2026-12-14 11:05"));
        assertTrue(text.contains("System-generated invoice. Demo data only."));
    }

    @Test
    void generatePdf_pendingInvoice_omitsPaymentSection() throws Exception {
        Invoice invoice = new Invoice();
        invoice.setId(2L);
        invoice.setInvoiceNo("INV-261214-PEND02");
        invoice.setAppointmentId(11L);
        invoice.setPatientId(21L);
        invoice.setDoctorId(2L);
        invoice.setPatientName("Neha Joshi");
        invoice.setDoctorName("Dr. Ananya Kapoor");
        invoice.setSpecialization("Pediatrics");
        invoice.setAppointmentNo("APT-261214-0002");
        invoice.setSlotStart(LocalDateTime.of(2026, 12, 14, 14, 0));
        invoice.setConsultationFee(new BigDecimal("650.00"));
        invoice.setDiscountAmount(new BigDecimal("0.00"));
        invoice.setTaxAmount(new BigDecimal("32.50"));
        invoice.setTotalAmount(new BigDecimal("682.50"));
        invoice.setStatus(InvoiceStatus.PENDING);
        invoice.setIssuedAt(LocalDateTime.of(2026, 12, 14, 14, 30));

        byte[] bytes = pdfService.generatePdf(invoice, List.of());

        assertTrue(new String(bytes, 0, 4, StandardCharsets.US_ASCII).startsWith("%PDF"));
        String text = extractText(bytes);
        assertTrue(text.contains("INV-261214-PEND02"));
        assertTrue(text.contains("PENDING"));
        assertTrue(text.contains("INR 682.50"));
        assertFalse(text.contains("Payment Details"));
    }

    @Test
    void generatePdf_invoiceWithoutSnapshots_rendersNotAvailableFallback() throws Exception {
        Invoice legacyInvoice = new Invoice();
        legacyInvoice.setId(3L);
        legacyInvoice.setInvoiceNo("INV-LEGACY-0003");
        legacyInvoice.setAppointmentId(12L);
        legacyInvoice.setPatientId(22L);
        legacyInvoice.setDoctorId(1L);
        legacyInvoice.setConsultationFee(new BigDecimal("500.00"));
        legacyInvoice.setDiscountAmount(new BigDecimal("0.00"));
        legacyInvoice.setTaxAmount(new BigDecimal("25.00"));
        legacyInvoice.setTotalAmount(new BigDecimal("525.00"));
        legacyInvoice.setStatus(InvoiceStatus.PENDING);
        legacyInvoice.setIssuedAt(LocalDateTime.of(2026, 12, 10, 9, 30));

        byte[] bytes = pdfService.generatePdf(legacyInvoice, List.of());

        assertTrue(new String(bytes, 0, 4, StandardCharsets.US_ASCII).startsWith("%PDF"));
        String text = extractText(bytes);
        assertTrue(text.contains("INV-LEGACY-0003"));
        assertTrue(text.contains("Not available"));
        assertTrue(text.contains("INR 525.00"));
    }

    private String extractText(byte[] pdfBytes) throws Exception {
        try (PdfReader reader = new PdfReader(pdfBytes)) {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            StringBuilder sb = new StringBuilder();
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                sb.append(extractor.getTextFromPage(page)).append('\n');
            }
            return sb.toString();
        }
    }
}
