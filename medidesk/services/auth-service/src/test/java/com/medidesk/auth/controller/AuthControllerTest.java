package com.medidesk.auth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medidesk.auth.config.SecurityConfig;
import com.medidesk.auth.dto.request.LoginRequest;
import com.medidesk.auth.dto.request.RegisterRequest;
import com.medidesk.auth.dto.response.AuthResponse;
import com.medidesk.auth.dto.response.UserProfileResponse;
import com.medidesk.auth.enums.Gender;
import com.medidesk.auth.exception.DuplicateResourceException;
import com.medidesk.auth.exception.InvalidCredentialsException;
import com.medidesk.auth.service.AuthService;
import com.medidesk.common.constants.Headers;
import com.medidesk.common.enums.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AuthService authService;

    @Test
    void register_validPayload_returns201() throws Exception {
        RegisterRequest req = new RegisterRequest(
                "Rohan Verma", "rohan@medidesk.test", "Password@123",
                "9876543210", LocalDate.of(1996, 5, 14), Gender.MALE, null
        );
        UserProfileResponse profile = new UserProfileResponse(
                1L, "Rohan Verma", "rohan@medidesk.test", "9876543210",
                Role.PATIENT, true, LocalDateTime.now(), null, null
        );
        when(authService.register(any())).thenReturn(AuthResponse.bearer("jwt-token", 3600000L, profile));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").value("jwt-token"))
                .andExpect(jsonPath("$.user.role").value("PATIENT"));
    }

    @Test
    void register_invalidPayload_returns400StandardError() throws Exception {
        String invalidJson = """
                {"fullName":"","email":"not-an-email","password":"123"}
                """;

        mockMvc.perform(post("/api/auth/register")
                        .header(Headers.CORRELATION_ID_HEADER, "corr-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.path").value("/api/auth/register"))
                .andExpect(jsonPath("$.correlationId").value("corr-123"));
    }

    @Test
    void register_duplicateEmail_returns409() throws Exception {
        RegisterRequest req = new RegisterRequest(
                "Rohan Verma", "rohan@medidesk.test", "Password@123",
                null, LocalDate.of(1996, 5, 14), Gender.MALE, null
        );
        when(authService.register(any())).thenThrow(new DuplicateResourceException("Email is already registered"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Email is already registered"));
    }

    @Test
    void login_badCredentials_returns401() throws Exception {
        when(authService.login(any())).thenThrow(new InvalidCredentialsException("Invalid email or password"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("x@y.com", "wrong"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }
}
