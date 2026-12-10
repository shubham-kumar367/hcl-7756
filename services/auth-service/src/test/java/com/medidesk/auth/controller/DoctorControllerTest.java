package com.medidesk.auth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medidesk.auth.config.SecurityConfig;
import com.medidesk.auth.dto.request.CreateDoctorRequest;
import com.medidesk.auth.dto.response.DoctorResponse;
import com.medidesk.auth.service.DoctorService;
import com.medidesk.common.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(DoctorController.class)
@Import(SecurityConfig.class)
class DoctorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private DoctorService doctorService;

    @Test
    void searchDoctors_withoutToken_returns401StandardError() throws Exception {
        mockMvc.perform(get("/api/doctors"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/doctors"));
    }

    @Test
    void searchDoctors_withPatientJwt_returns200() throws Exception {
        String token = jwtUtil.generateToken(10L, "patient@medidesk.test", "PATIENT");
        DoctorResponse doc = new DoctorResponse(1L, 2L, "Dr. Sharma", "dr@medidesk.test",
                "9800000001", "General", "MBBS", 10, new BigDecimal("500.00"), true);
        when(doctorService.searchDoctors(any(), eq(true), any()))
                .thenReturn(new PageImpl<>(List.of(doc), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/doctors")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].fullName").value("Dr. Sharma"));
    }

    @Test
    void listAllDoctorsForAdmin_asPatient_returns403() throws Exception {
        String token = jwtUtil.generateToken(10L, "patient@medidesk.test", "PATIENT");

        mockMvc.perform(get("/api/admin/doctors")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void createDoctor_asPatient_returns403() throws Exception {
        String token = jwtUtil.generateToken(10L, "patient@medidesk.test", "PATIENT");
        CreateDoctorRequest req = new CreateDoctorRequest(
                "Dr. New", "new@medidesk.test", "Password@123",
                null, "Dermatology", "MBBS", 4, new BigDecimal("600.00")
        );

        mockMvc.perform(post("/api/admin/doctors")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void createDoctor_asAdmin_returns201() throws Exception {
        String token = jwtUtil.generateToken(1L, "admin@medidesk.test", "ADMIN");
        CreateDoctorRequest req = new CreateDoctorRequest(
                "Dr. New", "new@medidesk.test", "Password@123",
                null, "Dermatology", "MBBS", 4, new BigDecimal("600.00")
        );
        DoctorResponse response = new DoctorResponse(5L, 12L, "Dr. New", "new@medidesk.test",
                null, "Dermatology", "MBBS", 4, new BigDecimal("600.00"), true);
        when(doctorService.createDoctor(any())).thenReturn(response);

        mockMvc.perform(post("/api/admin/doctors")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5));
    }
}
