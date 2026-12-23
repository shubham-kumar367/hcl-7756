package com.medidesk.auth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medidesk.auth.config.SecurityConfig;
import com.medidesk.auth.dto.request.UpdateUserStatusRequest;
import com.medidesk.auth.dto.response.UserProfileResponse;
import com.medidesk.auth.enums.Gender;
import com.medidesk.auth.exception.BadRequestException;
import com.medidesk.auth.exception.ResourceNotFoundException;
import com.medidesk.auth.service.AdminUserService;
import com.medidesk.common.enums.Role;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminUserController.class)
@Import(SecurityConfig.class)
class AdminUserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private AdminUserService adminUserService;

    @Test
    void listUsers_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void listUsers_asPatient_returns403() throws Exception {
        String token = jwtUtil.generateToken(5L, "patient@medidesk.test", "PATIENT");
        mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void listUsers_asAdminWithRoleFilter_returns200() throws Exception {
        String token = jwtUtil.generateToken(1L, "admin@medidesk.test", "ADMIN");
        UserProfileResponse patient = new UserProfileResponse(
                5L,
                "Rohan Verma",
                "patient@medidesk.test",
                "9800000005",
                Role.PATIENT,
                true,
                LocalDateTime.of(2026, 12, 1, 9, 0),
                new UserProfileResponse.PatientSummary(1L, LocalDate.of(1996, 5, 14), Gender.MALE, null),
                null
        );
        when(adminUserService.listUsers(eq(Role.PATIENT), eq(true), eq("rohan"), any()))
                .thenReturn(new PageImpl<>(List.of(patient), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/admin/users")
                        .param("role", "PATIENT")
                        .param("active", "true")
                        .param("query", "rohan")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].fullName").value("Rohan Verma"))
                .andExpect(jsonPath("$.content[0].role").value("PATIENT"))
                .andExpect(jsonPath("$.content[0].patientProfile.patientId").value(1));
    }

    @Test
    void updateUserStatus_asAdmin_returns200() throws Exception {
        String token = jwtUtil.generateToken(1L, "admin@medidesk.test", "ADMIN");
        UserProfileResponse updated = new UserProfileResponse(
                5L,
                "Rohan Verma",
                "patient@medidesk.test",
                "9800000005",
                Role.PATIENT,
                false,
                LocalDateTime.of(2026, 12, 1, 9, 0),
                new UserProfileResponse.PatientSummary(1L, LocalDate.of(1996, 5, 14), Gender.MALE, null),
                null
        );
        when(adminUserService.updateUserStatus(5L, false, 1L)).thenReturn(updated);

        mockMvc.perform(patch("/api/admin/users/5/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateUserStatusRequest(false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void updateUserStatus_selfDeactivation_returns400() throws Exception {
        String token = jwtUtil.generateToken(1L, "admin@medidesk.test", "ADMIN");
        when(adminUserService.updateUserStatus(1L, false, 1L))
                .thenThrow(new BadRequestException("You cannot deactivate your own admin account"));

        mockMvc.perform(patch("/api/admin/users/1/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateUserStatusRequest(false))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("You cannot deactivate your own admin account"));
    }

    @Test
    void updateUserStatus_missingUser_returns404() throws Exception {
        String token = jwtUtil.generateToken(1L, "admin@medidesk.test", "ADMIN");
        when(adminUserService.updateUserStatus(999L, false, 1L))
                .thenThrow(new ResourceNotFoundException("User not found with id: 999"));

        mockMvc.perform(patch("/api/admin/users/999/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateUserStatusRequest(false))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void updateUserStatus_asReceptionist_returns403() throws Exception {
        String token = jwtUtil.generateToken(2L, "reception@medidesk.test", "RECEPTIONIST");

        mockMvc.perform(patch("/api/admin/users/5/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateUserStatusRequest(false))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }
}
