package com.medidesk.auth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medidesk.auth.config.SecurityConfig;
import com.medidesk.auth.dto.request.CreateReceptionistRequest;
import com.medidesk.auth.dto.request.UpdateReceptionistRequest;
import com.medidesk.auth.dto.response.ReceptionistResponse;
import com.medidesk.auth.exception.DuplicateResourceException;
import com.medidesk.auth.service.ReceptionistService;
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

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ReceptionistController.class)
@Import(SecurityConfig.class)
class ReceptionistControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private ReceptionistService receptionistService;

    @Test
    void listReceptionists_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/admin/receptionists"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void createReceptionist_asPatient_returns403() throws Exception {
        String token = jwtUtil.generateToken(10L, "patient@medidesk.test", "PATIENT");
        CreateReceptionistRequest req = new CreateReceptionistRequest(
                "Kavita Rao", "kavita@medidesk.test", "Password@123", "9800000010"
        );

        mockMvc.perform(post("/api/admin/receptionists")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void listReceptionists_asAdmin_returns200() throws Exception {
        String token = jwtUtil.generateToken(1L, "admin@medidesk.test", "ADMIN");
        ReceptionistResponse item = new ReceptionistResponse(
                2L, "Priya Nair", "reception@medidesk.test", "9800000002", true,
                LocalDateTime.of(2026, 12, 1, 9, 0)
        );
        when(receptionistService.listReceptionists(any(), any()))
                .thenReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/admin/receptionists")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("reception@medidesk.test"));
    }

    @Test
    void createReceptionist_asAdmin_returns201() throws Exception {
        String token = jwtUtil.generateToken(1L, "admin@medidesk.test", "ADMIN");
        CreateReceptionistRequest req = new CreateReceptionistRequest(
                "Kavita Rao", "kavita@medidesk.test", "Password@123", "9800000010"
        );
        ReceptionistResponse response = new ReceptionistResponse(
                7L, "Kavita Rao", "kavita@medidesk.test", "9800000010", true,
                LocalDateTime.of(2026, 12, 22, 10, 0)
        );
        when(receptionistService.createReceptionist(any())).thenReturn(response);

        mockMvc.perform(post("/api/admin/receptionists")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.fullName").value("Kavita Rao"));
    }

    @Test
    void createReceptionist_invalidEmail_returns400() throws Exception {
        String token = jwtUtil.generateToken(1L, "admin@medidesk.test", "ADMIN");
        CreateReceptionistRequest req = new CreateReceptionistRequest(
                "Kavita Rao", "not-an-email", "Password@123", null
        );

        mockMvc.perform(post("/api/admin/receptionists")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void createReceptionist_duplicateEmail_returns409() throws Exception {
        String token = jwtUtil.generateToken(1L, "admin@medidesk.test", "ADMIN");
        CreateReceptionistRequest req = new CreateReceptionistRequest(
                "Kavita Rao", "reception@medidesk.test", "Password@123", null
        );
        when(receptionistService.createReceptionist(any()))
                .thenThrow(new DuplicateResourceException("Email is already registered"));

        mockMvc.perform(post("/api/admin/receptionists")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void updateReceptionist_asAdmin_returns200() throws Exception {
        String token = jwtUtil.generateToken(1L, "admin@medidesk.test", "ADMIN");
        UpdateReceptionistRequest req = new UpdateReceptionistRequest("Priya Sharma", "9800000099", false);
        ReceptionistResponse res = new ReceptionistResponse(
                2L, "Priya Sharma", "reception@medidesk.test", "9800000099", false,
                LocalDateTime.of(2026, 12, 1, 9, 0)
        );
        when(receptionistService.updateReceptionist(eq(2L), any())).thenReturn(res);

        mockMvc.perform(put("/api/admin/receptionists/2")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }
}
