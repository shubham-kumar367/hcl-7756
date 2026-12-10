package com.medidesk.scheduling.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medidesk.common.security.JwtUtil;
import com.medidesk.scheduling.config.SecurityConfig;
import com.medidesk.scheduling.dto.request.CreateAvailabilityRequest;
import com.medidesk.scheduling.dto.response.AvailabilityResponse;
import com.medidesk.scheduling.dto.response.SlotResponse;
import com.medidesk.scheduling.exception.ServiceUnavailableException;
import com.medidesk.scheduling.service.AvailabilityService;
import com.medidesk.scheduling.service.LeaveService;
import com.medidesk.scheduling.service.SlotService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({SlotController.class, AvailabilityController.class, LeaveController.class})
@Import(SecurityConfig.class)
class SlotAndAvailabilityControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private SlotService slotService;
    @MockitoBean
    private AvailabilityService availabilityService;
    @MockitoBean
    private LeaveService leaveService;

    @Test
    void getSlots_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/doctors/1/slots").param("date", "2026-12-15"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void getSlots_withPatientToken_returns200() throws Exception {
        String token = jwtUtil.generateToken(5L, "patient@medidesk.test", "PATIENT");
        SlotResponse slot = new SlotResponse(
                1L,
                LocalDateTime.of(2026, 12, 15, 9, 0),
                LocalDateTime.of(2026, 12, 15, 9, 30),
                30,
                true
        );
        when(slotService.getAvailableSlots(1L, LocalDate.of(2026, 12, 15))).thenReturn(List.of(slot));

        mockMvc.perform(get("/api/doctors/1/slots")
                        .param("date", "2026-12-15")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].durationMinutes").value(30))
                .andExpect(jsonPath("$[0].available").value(true));
    }

    @Test
    void getSlots_whenAuthServiceUnavailable_returns503() throws Exception {
        String token = jwtUtil.generateToken(5L, "patient@medidesk.test", "PATIENT");
        when(slotService.getAvailableSlots(eq(1L), any()))
                .thenThrow(new ServiceUnavailableException("Auth service is temporarily unavailable"));

        mockMvc.perform(get("/api/doctors/1/slots")
                        .param("date", "2026-12-15")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503));
    }

    @Test
    void addAvailability_asPatient_returns403() throws Exception {
        String token = jwtUtil.generateToken(5L, "patient@medidesk.test", "PATIENT");
        CreateAvailabilityRequest req = new CreateAvailabilityRequest(
                1, LocalTime.of(9, 0), LocalTime.of(12, 0), 30
        );

        mockMvc.perform(post("/api/doctors/1/availability")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void addAvailability_asDoctor_returns201() throws Exception {
        String token = jwtUtil.generateToken(3L, "dr@medidesk.test", "DOCTOR");
        CreateAvailabilityRequest req = new CreateAvailabilityRequest(
                1, LocalTime.of(9, 0), LocalTime.of(12, 0), 30
        );
        when(availabilityService.addAvailability(eq(1L), any(), any()))
                .thenReturn(new AvailabilityResponse(10L, 1L, 1, LocalTime.of(9, 0), LocalTime.of(12, 0), 30));

        mockMvc.perform(post("/api/doctors/1/availability")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10));
    }
}
