package com.medidesk.billing.controller;

import com.medidesk.billing.config.SecurityConfig;
import com.medidesk.billing.dto.response.RevenueReportResponse;
import com.medidesk.billing.enums.PaymentMethod;
import com.medidesk.billing.service.BillingReportService;
import com.medidesk.common.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BillingReportController.class)
@Import(SecurityConfig.class)
class BillingReportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private BillingReportService reportService;

    @Test
    void revenueReport_asReceptionist_returns403() throws Exception {
        String token = jwtUtil.generateToken(2L, "reception@medidesk.test", "RECEPTIONIST");

        mockMvc.perform(get("/api/reports/revenue")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void revenueReport_asAdmin_returns200() throws Exception {
        String token = jwtUtil.generateToken(1L, "admin@medidesk.test", "ADMIN");
        when(reportService.getRevenueReport(any(), any())).thenReturn(
                new RevenueReportResponse(
                        LocalDate.of(2026, 12, 5),
                        LocalDate.of(2026, 12, 11),
                        3L, 2L, 1L,
                        new BigDecimal("1575.00"),
                        new BigDecimal("1050.00"),
                        new BigDecimal("525.00"),
                        new BigDecimal("0.00"),
                        Map.of(PaymentMethod.UPI, new BigDecimal("1050.00")),
                        List.of()
                )
        );

        mockMvc.perform(get("/api/reports/revenue")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.collectedRevenue").value(1050.00))
                .andExpect(jsonPath("$.totalInvoices").value(3));
    }

    @Test
    void exportRevenueReportCsv_asAdmin_returnsCsvAttachment() throws Exception {
        String token = jwtUtil.generateToken(1L, "admin@medidesk.test", "ADMIN");
        LocalDate from = LocalDate.of(2026, 12, 5);
        LocalDate to = LocalDate.of(2026, 12, 11);
        when(reportService.exportRevenueReportCsv(any(), any())).thenReturn(
                new BillingReportService.RevenueReportCsv(
                        from, to,
                        "From,To,Total Invoices\n2026-12-05,2026-12-11,3\n".getBytes(StandardCharsets.UTF_8)
                )
        );

        mockMvc.perform(get("/api/reports/revenue/csv")
                        .param("from", "2026-12-05")
                        .param("to", "2026-12-11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("text/csv")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("revenue-report-2026-12-05-to-2026-12-11.csv")))
                .andExpect(content().string(containsString("2026-12-05,2026-12-11,3")));
    }

    @Test
    void exportRevenueReportCsv_asReceptionist_returns403() throws Exception {
        String token = jwtUtil.generateToken(2L, "reception@medidesk.test", "RECEPTIONIST");

        mockMvc.perform(get("/api/reports/revenue/csv")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }
}
