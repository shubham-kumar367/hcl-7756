package com.medidesk.scheduling.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medidesk.common.security.JwtUtil;
import com.medidesk.scheduling.config.SecurityConfig;
import com.medidesk.scheduling.dto.request.CreateFeedbackRequest;
import com.medidesk.scheduling.dto.request.UpdateFeedbackVisibilityRequest;
import com.medidesk.scheduling.dto.response.*;
import com.medidesk.scheduling.enums.FeedbackStatus;
import com.medidesk.scheduling.exception.DuplicateResourceException;
import com.medidesk.scheduling.exception.ResourceNotFoundException;
import com.medidesk.scheduling.service.FeedbackService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(FeedbackController.class)
@Import(SecurityConfig.class)
class FeedbackControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private FeedbackService feedbackService;

    @Test
    void createFeedback_withoutToken_returns401() throws Exception {
        CreateFeedbackRequest req = new CreateFeedbackRequest(5, "Great doctor");

        mockMvc.perform(post("/api/appointments/10/feedback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void createFeedback_asDoctor_returns403() throws Exception {
        String token = jwtUtil.generateToken(3L, "doctor@medidesk.test", "DOCTOR");
        CreateFeedbackRequest req = new CreateFeedbackRequest(5, "Self review");

        mockMvc.perform(post("/api/appointments/10/feedback")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void createFeedback_asAnotherPatient_returns403() throws Exception {
        String token = jwtUtil.generateToken(200L, "other@medidesk.test", "PATIENT");
        when(feedbackService.createFeedback(eq(10L), any(), any()))
                .thenThrow(new AccessDeniedException("Patients can only give feedback for their own appointments"));

        mockMvc.perform(post("/api/appointments/10/feedback")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateFeedbackRequest(4, "Nice"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void createFeedback_invalidRating_returns400() throws Exception {
        String token = jwtUtil.generateToken(100L, "patient@medidesk.test", "PATIENT");

        mockMvc.perform(post("/api/appointments/10/feedback")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateFeedbackRequest(0, "Bad"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void createFeedback_duplicate_returns409() throws Exception {
        String token = jwtUtil.generateToken(100L, "patient@medidesk.test", "PATIENT");
        when(feedbackService.createFeedback(eq(10L), any(), any()))
                .thenThrow(new DuplicateResourceException("Feedback has already been submitted for this appointment"));

        mockMvc.perform(post("/api/appointments/10/feedback")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateFeedbackRequest(5, "Again"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void createFeedback_asOwnerPatient_returns201() throws Exception {
        String token = jwtUtil.generateToken(100L, "patient@medidesk.test", "PATIENT");
        LocalDateTime now = LocalDateTime.of(2026, 12, 30, 10, 0);
        FeedbackResponse response = new FeedbackResponse(
                1L, 10L, 1L, 5, "Very attentive", FeedbackStatus.VISIBLE, true, true, now, now
        );
        when(feedbackService.createFeedback(eq(10L), any(), any())).thenReturn(response);

        mockMvc.perform(post("/api/appointments/10/feedback")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateFeedbackRequest(5, "Very attentive"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.canEdit").value(true));
    }

    @Test
    void getAppointmentFeedback_notFound_returns404() throws Exception {
        String token = jwtUtil.generateToken(100L, "patient@medidesk.test", "PATIENT");
        when(feedbackService.getAppointmentFeedback(eq(999L), any()))
                .thenThrow(new ResourceNotFoundException("Feedback not found for appointment with id: 999"));

        mockMvc.perform(get("/api/appointments/999/feedback")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getPublicDoctorFeedback_hidesAllPatientIdentityFields() throws Exception {
        String token = jwtUtil.generateToken(100L, "patient@medidesk.test", "PATIENT");
        PublicFeedbackResponse item = new PublicFeedbackResponse(
                5L, 5, "Helpful advice", "Verified patient", LocalDateTime.of(2026, 12, 30, 9, 0)
        );
        when(feedbackService.getPublicDoctorFeedback(eq(1L), any()))
                .thenReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/doctors/1/feedback")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].authorLabel").value("Verified patient"))
                .andExpect(content().string(not(containsString("patientId"))))
                .andExpect(content().string(not(containsString("patientName"))))
                .andExpect(content().string(not(containsString("appointmentId"))));
    }

    @Test
    void getDoctorRatingsBulk_returns200() throws Exception {
        String token = jwtUtil.generateToken(100L, "patient@medidesk.test", "PATIENT");
        when(feedbackService.getDoctorRatingsBulk(List.of(1L, 2L))).thenReturn(List.of(
                new DoctorRatingResponse(1L, new BigDecimal("4.5"), 10, Map.of(5, 6, 4, 3, 3, 1, 2, 0, 1, 0)),
                new DoctorRatingResponse(2L, null, 0, Map.of(5, 0, 4, 0, 3, 0, 2, 0, 1, 0))
        ));

        mockMvc.perform(get("/api/doctors/ratings?doctorIds=1,2")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].doctorId").value(1))
                .andExpect(jsonPath("$[0].averageRating").value(4.5))
                .andExpect(jsonPath("$[1].ratingCount").value(0));
    }

    @Test
    void updateVisibility_asPatient_returns403() throws Exception {
        String token = jwtUtil.generateToken(100L, "patient@medidesk.test", "PATIENT");

        mockMvc.perform(patch("/api/feedback/5/visibility")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateFeedbackVisibilityRequest(FeedbackStatus.HIDDEN))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void updateVisibilityAndListModeration_asAdmin_returns200() throws Exception {
        String token = jwtUtil.generateToken(1L, "admin@medidesk.test", "ADMIN");
        LocalDateTime now = LocalDateTime.of(2026, 12, 30, 10, 0);
        AdminFeedbackResponse moderated = new AdminFeedbackResponse(
                5L, 10L, 1L, 4, "Masked comment", FeedbackStatus.HIDDEN, now, now
        );
        when(feedbackService.updateVisibility(eq(5L), any(), any())).thenReturn(moderated);
        when(feedbackService.listAdminFeedback(eq(1L), eq(4), any(), any()))
                .thenReturn(new PageImpl<>(List.of(moderated), PageRequest.of(0, 10), 1));

        mockMvc.perform(patch("/api/feedback/5/visibility")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateFeedbackVisibilityRequest(FeedbackStatus.HIDDEN))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("HIDDEN"));

        mockMvc.perform(get("/api/admin/feedback?doctorId=1&rating=4")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].appointmentId").value(10));
    }
}
