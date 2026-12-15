package com.medidesk.auth.controller;

import com.medidesk.auth.config.SecurityConfig;
import com.medidesk.auth.dto.response.InternalContactResponse;
import com.medidesk.auth.exception.ResourceNotFoundException;
import com.medidesk.auth.service.UserContactService;
import com.medidesk.common.constants.Headers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InternalUserController.class)
@Import(SecurityConfig.class)
class InternalUserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserContactService userContactService;

    @Test
    void getUserContact_withoutServiceToken_returns401() throws Exception {
        mockMvc.perform(get("/internal/users/5/contact"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void getUserContact_withWrongServiceToken_returns401() throws Exception {
        mockMvc.perform(get("/internal/users/5/contact")
                        .header(Headers.INTERNAL_TOKEN_HEADER, "wrong-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void getUserContact_withValidServiceToken_returns200() throws Exception {
        when(userContactService.getUserContact(5L))
                .thenReturn(new InternalContactResponse(5L, "Rohan Verma", "patient@medidesk.local", true));

        mockMvc.perform(get("/internal/users/5/contact")
                        .header(Headers.INTERNAL_TOKEN_HEADER, "test-internal-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(5))
                .andExpect(jsonPath("$.fullName").value("Rohan Verma"))
                .andExpect(jsonPath("$.email").value("patient@medidesk.local"))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void getUserContact_unknownUser_returns404() throws Exception {
        when(userContactService.getUserContact(999L))
                .thenThrow(new ResourceNotFoundException("User not found with id: 999"));

        mockMvc.perform(get("/internal/users/999/contact")
                        .header(Headers.INTERNAL_TOKEN_HEADER, "test-internal-token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
