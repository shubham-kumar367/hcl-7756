package com.medidesk.scheduling.controller;

import com.medidesk.scheduling.dto.request.CreateFeedbackRequest;
import com.medidesk.scheduling.dto.request.UpdateFeedbackRequest;
import com.medidesk.scheduling.dto.request.UpdateFeedbackVisibilityRequest;
import com.medidesk.scheduling.dto.response.*;
import com.medidesk.scheduling.security.AuthenticatedUser;
import com.medidesk.scheduling.service.FeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Tag(name = "Feedback & Ratings", description = "Patient consultation feedback, moderation, and doctor rating summaries")
public class FeedbackController {

    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @PostMapping("/api/appointments/{id}/feedback")
    @PreAuthorize("hasRole('PATIENT')")
    @Operation(summary = "Submit feedback for a completed appointment (owner patient only)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Feedback created"),
            @ApiResponse(responseCode = "400", description = "Invalid input or appointment not eligible"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Not the owner patient"),
            @ApiResponse(responseCode = "404", description = "Appointment not found"),
            @ApiResponse(responseCode = "409", description = "Feedback already submitted")
    })
    public ResponseEntity<FeedbackResponse> createFeedback(
            @PathVariable Long id,
            @Valid @RequestBody CreateFeedbackRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(feedbackService.createFeedback(id, request, actor));
    }

    @GetMapping("/api/appointments/{id}/feedback")
    @PreAuthorize("hasAnyRole('PATIENT','DOCTOR','RECEPTIONIST','ADMIN')")
    @Operation(summary = "Get feedback for an appointment (owner patient, appointment doctor, receptionist, admin)")
    public ResponseEntity<FeedbackResponse> getAppointmentFeedback(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(feedbackService.getAppointmentFeedback(id, actor));
    }

    @PutMapping("/api/appointments/{id}/feedback")
    @PreAuthorize("hasRole('PATIENT')")
    @Operation(summary = "Edit feedback within the configured edit window (owner patient only)")
    public ResponseEntity<FeedbackResponse> updateFeedback(
            @PathVariable Long id,
            @Valid @RequestBody UpdateFeedbackRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(feedbackService.updateFeedback(id, request, actor));
    }

    @DeleteMapping("/api/appointments/{id}/feedback")
    @PreAuthorize("hasAnyRole('PATIENT','ADMIN')")
    @Operation(summary = "Delete feedback (owner patient within edit window, or admin)")
    public ResponseEntity<Void> deleteFeedback(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        feedbackService.deleteFeedback(id, actor);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/doctors/{doctorId}/rating")
    @Operation(summary = "Get a doctor's aggregated rating summary and 1..5 star distribution")
    public ResponseEntity<DoctorRatingResponse> getDoctorRating(@PathVariable Long doctorId) {
        return ResponseEntity.ok(feedbackService.getDoctorRating(doctorId));
    }

    @GetMapping("/api/doctors/ratings")
    @Operation(summary = "Get bulk rating summaries for up to 50 doctors")
    public ResponseEntity<List<DoctorRatingResponse>> getDoctorRatingsBulk(
            @RequestParam List<Long> doctorIds) {
        return ResponseEntity.ok(feedbackService.getDoctorRatingsBulk(doctorIds));
    }

    @GetMapping("/api/doctors/{doctorId}/feedback")
    @Operation(summary = "Get anonymized, newest-first visible feedback comments for a doctor")
    public ResponseEntity<Page<PublicFeedbackResponse>> getPublicDoctorFeedback(
            @PathVariable Long doctorId,
            @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(feedbackService.getPublicDoctorFeedback(doctorId, pageable));
    }

    @PatchMapping("/api/feedback/{id}/visibility")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Hide or unhide a feedback comment (Admin moderation)")
    public ResponseEntity<AdminFeedbackResponse> updateVisibility(
            @PathVariable Long id,
            @Valid @RequestBody UpdateFeedbackVisibilityRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(feedbackService.updateVisibility(id, request, actor));
    }

    @GetMapping("/api/admin/feedback")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "List feedback for admin moderation with optional doctorId and rating filters")
    public ResponseEntity<Page<AdminFeedbackResponse>> listAdminFeedback(
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) Integer rating,
            @PageableDefault(size = 10) Pageable pageable,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(feedbackService.listAdminFeedback(doctorId, rating, pageable, actor));
    }

    @GetMapping("/api/admin/feedback/summary")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get clinic-wide feedback average rating and total count (Admin only)")
    public ResponseEntity<AdminFeedbackSummaryResponse> getAdminFeedbackSummary(
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(feedbackService.getAdminFeedbackSummary(actor));
    }
}
