package com.medidesk.scheduling.controller;

import com.medidesk.scheduling.dto.request.CreateAvailabilityRequest;
import com.medidesk.scheduling.dto.response.AvailabilityResponse;
import com.medidesk.scheduling.security.AuthenticatedUser;
import com.medidesk.scheduling.service.AvailabilityService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/doctors/{id}/availability")
public class AvailabilityController {

    private final AvailabilityService availabilityService;

    public AvailabilityController(AvailabilityService availabilityService) {
        this.availabilityService = availabilityService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('DOCTOR','ADMIN')")
    public ResponseEntity<AvailabilityResponse> addAvailability(
            @PathVariable("id") Long doctorId,
            @Valid @RequestBody CreateAvailabilityRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(availabilityService.addAvailability(doctorId, request, actor));
    }

    @GetMapping
    public ResponseEntity<List<AvailabilityResponse>> getAvailability(@PathVariable("id") Long doctorId) {
        return ResponseEntity.ok(availabilityService.getDoctorAvailability(doctorId));
    }

    @DeleteMapping("/{availabilityId}")
    @PreAuthorize("hasAnyRole('DOCTOR','ADMIN')")
    public ResponseEntity<Void> deleteAvailability(
            @PathVariable("id") Long doctorId,
            @PathVariable Long availabilityId,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        availabilityService.deleteAvailability(doctorId, availabilityId, actor);
        return ResponseEntity.noContent().build();
    }
}
