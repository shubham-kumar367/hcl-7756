package com.medidesk.auth.controller;

import com.medidesk.auth.config.SecurityConfig;
import com.medidesk.auth.dto.response.InternalDoctorResponse;
import com.medidesk.auth.service.DoctorService;
import com.medidesk.common.constants.Headers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InternalDoctorController.class)
@Import(SecurityConfig.class)
class InternalDoctorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DoctorService doctorService;

    @Test
    void getInternalDoctor_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/internal/doctors/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void getInternalDoctor_withValidInternalToken_returns200() throws Exception {
        when(doctorService.getInternalDoctor(1L)).thenReturn(
                new InternalDoctorResponse(1L, 2L, "Dr. Sharma", "General Medicine", new BigDecimal("500.00"), true)
        );

        mockMvc.perform(get("/internal/doctors/1")
                        .header(Headers.INTERNAL_TOKEN_HEADER, "test-internal-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consultationFee").value(500.00))
                .andExpect(jsonPath("$.active").value(true));
    }
}
