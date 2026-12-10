package com.medidesk.scheduling.controller;

import com.medidesk.scheduling.dto.request.CreateLeaveRequest;
import com.medidesk.scheduling.dto.response.LeaveResponse;
import com.medidesk.scheduling.security.AuthenticatedUser;
import com.medidesk.scheduling.service.LeaveService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/doctors/{id}/leaves")
public class LeaveController {

    private final LeaveService leaveService;

    public LeaveController(LeaveService leaveService) {
        this.leaveService = leaveService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('DOCTOR','ADMIN')")
    public ResponseEntity<LeaveResponse> addLeave(
            @PathVariable("id") Long doctorId,
            @Valid @RequestBody CreateLeaveRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(leaveService.addLeave(doctorId, request, actor));
    }

    @GetMapping
    public ResponseEntity<List<LeaveResponse>> getLeaves(@PathVariable("id") Long doctorId) {
        return ResponseEntity.ok(leaveService.getDoctorLeaves(doctorId));
    }

    @DeleteMapping("/{leaveId}")
    @PreAuthorize("hasAnyRole('DOCTOR','ADMIN')")
    public ResponseEntity<Void> deleteLeave(
            @PathVariable("id") Long doctorId,
            @PathVariable Long leaveId,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        leaveService.deleteLeave(doctorId, leaveId, actor);
        return ResponseEntity.noContent().build();
    }
}
