package com.medidesk.billing.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medidesk.billing.config.SecurityConfig;
import com.medidesk.billing.dto.request.ApplyDiscountRequest;
import com.medidesk.billing.dto.request.RecordPaymentRequest;
import com.medidesk.billing.dto.response.InvoicePdfFile;
import com.medidesk.billing.dto.response.InvoiceResponse;
import com.medidesk.billing.enums.InvoiceStatus;
import com.medidesk.billing.enums.PaymentMethod;
import com.medidesk.billing.exception.ConflictException;
import com.medidesk.billing.exception.ResourceNotFoundException;
import com.medidesk.billing.exception.TooManyRequestsException;
import com.medidesk.billing.service.InvoiceService;
import com.medidesk.common.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(InvoiceController.class)
@Import(SecurityConfig.class)
class InvoiceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private InvoiceService invoiceService;

    @Test
    void listInvoices_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/invoices"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void applyDiscount_asPatient_returns403() throws Exception {
        String token = jwtUtil.generateToken(10L, "patient@medidesk.test", "PATIENT");

        mockMvc.perform(patch("/api/invoices/1/discount")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApplyDiscountRequest(new BigDecimal("50.00")))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void recordPayment_asPatient_returns403() throws Exception {
        String token = jwtUtil.generateToken(10L, "patient@medidesk.test", "PATIENT");

        mockMvc.perform(post("/api/invoices/1/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new RecordPaymentRequest(new BigDecimal("525.00"), PaymentMethod.UPI, "REF"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void recordPayment_duplicatePayment_returns409StandardError() throws Exception {
        String token = jwtUtil.generateToken(2L, "reception@medidesk.test", "RECEPTIONIST");
        when(invoiceService.recordPayment(eq(1L), any(), any()))
                .thenThrow(new ConflictException("Invoice is already paid; duplicate payment rejected"));

        mockMvc.perform(post("/api/invoices/1/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new RecordPaymentRequest(new BigDecimal("525.00"), PaymentMethod.CASH, null))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Invoice is already paid; duplicate payment rejected"));
    }

    @Test
    void recordPayment_asReceptionist_returns201() throws Exception {
        String token = jwtUtil.generateToken(2L, "reception@medidesk.test", "RECEPTIONIST");
        InvoiceResponse resp = new InvoiceResponse(
                1L, "INV-261210-ABC123", 42L, 20L, 1L,
                "Rohan Verma", "Dr. Vikram Sharma", "General Medicine", "APT-261210-ABC123",
                LocalDateTime.of(2026, 12, 10, 9, 0),
                new BigDecimal("500.00"), new BigDecimal("0.00"), new BigDecimal("25.00"),
                new BigDecimal("525.00"), InvoiceStatus.PAID, null, LocalDateTime.now(), 1, List.of()
        );
        when(invoiceService.recordPayment(eq(1L), any(), any())).thenReturn(resp);

        mockMvc.perform(post("/api/invoices/1/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new RecordPaymentRequest(new BigDecimal("525.00"), PaymentMethod.CARD, "TXN-1"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.totalAmount").value(525.00));
    }

    @Test
    void downloadInvoicePdf_authorized_returns200PdfAttachment() throws Exception {
        String token = jwtUtil.generateToken(10L, "patient@medidesk.test", "PATIENT");
        byte[] samplePdf = "%PDF-1.4\n1 0 obj\n".getBytes();
        when(invoiceService.generateInvoicePdf(eq(1L), any()))
                .thenReturn(new InvoicePdfFile("INV-261210-ABC123", samplePdf));

        mockMvc.perform(get("/api/invoices/1/pdf")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("attachment; filename=\"invoice-INV-261210-ABC123.pdf\"")))
                .andExpect(content().bytes(samplePdf));
    }

    @Test
    void downloadInvoicePdf_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/invoices/1/pdf"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void downloadInvoicePdf_anotherPatient_returns403() throws Exception {
        String token = jwtUtil.generateToken(99L, "other@medidesk.test", "PATIENT");
        when(invoiceService.generateInvoicePdf(eq(1L), any()))
                .thenThrow(new AccessDeniedException("Patients can only view their own invoices"));

        mockMvc.perform(get("/api/invoices/1/pdf")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void downloadInvoicePdf_unknownId_returns404() throws Exception {
        String token = jwtUtil.generateToken(1L, "admin@medidesk.test", "ADMIN");
        when(invoiceService.generateInvoicePdf(eq(999L), any()))
                .thenThrow(new ResourceNotFoundException("Invoice not found with id: 999"));

        mockMvc.perform(get("/api/invoices/999/pdf")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void resendInvoiceEmail_asReceptionist_returns202() throws Exception {
        String token = jwtUtil.generateToken(2L, "reception@medidesk.test", "RECEPTIONIST");

        mockMvc.perform(post("/api/invoices/1/resend-email")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value("Invoice email queued for delivery"));
    }

    @Test
    void resendInvoiceEmail_asPatient_returns403() throws Exception {
        String token = jwtUtil.generateToken(10L, "patient@medidesk.test", "PATIENT");

        mockMvc.perform(post("/api/invoices/1/resend-email")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void resendInvoiceEmail_rateLimited_returns429() throws Exception {
        String token = jwtUtil.generateToken(2L, "reception@medidesk.test", "RECEPTIONIST");
        doThrow(new TooManyRequestsException("Please wait at least 30 seconds before resending this invoice email"))
                .when(invoiceService).resendInvoiceEmail(eq(1L), any());

        mockMvc.perform(post("/api/invoices/1/resend-email")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429));
    }
}
