package com.medidesk.scheduling.controller;

import com.medidesk.common.security.JwtUtil;
import com.medidesk.scheduling.config.SecurityConfig;
import com.medidesk.scheduling.dto.response.DailyReportResponse;
import com.medidesk.scheduling.enums.AppointmentStatus;
import com.medidesk.scheduling.service.ReportService;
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

@WebMvcTest(ReportController.class)
@Import(SecurityConfig.class)
class ReportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private ReportService reportService;

    @Test
    void dailyReport_asPatient_returns403() throws Exception {
        String token = jwtUtil.generateToken(10L, "patient@medidesk.test", "PATIENT");

        mockMvc.perform(get("/api/reports/daily")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void dailyReport_asDoctor_returns403() throws Exception {
        String token = jwtUtil.generateToken(3L, "doctor@medidesk.test", "DOCTOR");

        mockMvc.perform(get("/api/reports/daily")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void dailyReport_asReceptionist_returns200() throws Exception {
        String token = jwtUtil.generateToken(2L, "reception@medidesk.test", "RECEPTIONIST");
        when(reportService.getDailyReport(any())).thenReturn(
                new DailyReportResponse(
                        LocalDate.of(2026, 12, 11),
                        5L,
                        Map.of(AppointmentStatus.COMPLETED, 4L, AppointmentStatus.NO_SHOW, 1L),
                        1L,
                        new BigDecimal("20.00"),
                        List.of()
                )
        );

        mockMvc.perform(get("/api/reports/daily").param("date", "2026-12-11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAppointments").value(5))
                .andExpect(jsonPath("$.noShowRate").value(20.00));
    }
}
