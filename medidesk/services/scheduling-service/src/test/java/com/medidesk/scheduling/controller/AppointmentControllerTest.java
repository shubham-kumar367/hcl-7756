package com.medidesk.scheduling.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medidesk.common.security.JwtUtil;
import com.medidesk.scheduling.config.SecurityConfig;
import com.medidesk.scheduling.dto.request.BookAppointmentRequest;
import com.medidesk.scheduling.dto.response.AppointmentResponse;
import com.medidesk.scheduling.enums.AppointmentStatus;
import com.medidesk.scheduling.exception.ServiceUnavailableException;
import com.medidesk.scheduling.exception.SlotAlreadyBookedException;
import com.medidesk.scheduling.service.AppointmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AppointmentController.class)
@Import(SecurityConfig.class)
class AppointmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private AppointmentService appointmentService;

    @Test
    void bookAppointment_withoutToken_returns401() throws Exception {
        BookAppointmentRequest req = new BookAppointmentRequest(1L, null, LocalDateTime.of(2026, 12, 15, 10, 0), "Checkup");

        mockMvc.perform(post("/api/appointments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void bookAppointment_asDoctor_returns403() throws Exception {
        String token = jwtUtil.generateToken(3L, "dr@medidesk.test", "DOCTOR");
        BookAppointmentRequest req = new BookAppointmentRequest(1L, 20L, LocalDateTime.of(2026, 12, 15, 10, 0), "Checkup");

        mockMvc.perform(post("/api/appointments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void bookAppointment_asPatient_returns201() throws Exception {
        String token = jwtUtil.generateToken(100L, "patient@medidesk.test", "PATIENT");
        LocalDateTime slotStart = LocalDateTime.of(2026, 12, 15, 10, 0);
        BookAppointmentRequest req = new BookAppointmentRequest(1L, null, slotStart, "Checkup");
        AppointmentResponse resp = new AppointmentResponse(
                1L, "APT-261215-ABCDEF", 1L, 20L, slotStart, slotStart.plusMinutes(30),
                AppointmentStatus.BOOKED, "Checkup", new BigDecimal("500.00"), 100L, 0,
                LocalDateTime.now(), LocalDateTime.now()
        );
        when(appointmentService.bookAppointment(any(), any())).thenReturn(resp);

        mockMvc.perform(post("/api/appointments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.appointmentNo").value("APT-261215-ABCDEF"))
                .andExpect(jsonPath("$.feeSnapshot").value(500.00));
    }

    @Test
    void bookAppointment_slotTaken_returns409StandardError() throws Exception {
        String token = jwtUtil.generateToken(100L, "patient@medidesk.test", "PATIENT");
        BookAppointmentRequest req = new BookAppointmentRequest(1L, null, LocalDateTime.of(2026, 12, 15, 10, 0), null);
        when(appointmentService.bookAppointment(any(), any()))
                .thenThrow(new SlotAlreadyBookedException("Selected slot is no longer available"));

        mockMvc.perform(post("/api/appointments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Selected slot is no longer available"));
    }

    @Test
    void bookAppointment_authDown_returns503() throws Exception {
        String token = jwtUtil.generateToken(100L, "patient@medidesk.test", "PATIENT");
        BookAppointmentRequest req = new BookAppointmentRequest(1L, null, LocalDateTime.of(2026, 12, 15, 10, 0), null);
        when(appointmentService.bookAppointment(any(), any()))
                .thenThrow(new ServiceUnavailableException("Auth service is temporarily unavailable"));

        mockMvc.perform(post("/api/appointments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503));
    }

    @Test
    void getHistory_asPatient_returns403() throws Exception {
        String token = jwtUtil.generateToken(100L, "patient@medidesk.test", "PATIENT");

        mockMvc.perform(get("/api/appointments/1/history")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }
}
