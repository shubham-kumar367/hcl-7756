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
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
}
