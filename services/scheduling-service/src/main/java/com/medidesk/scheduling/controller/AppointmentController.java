package com.medidesk.scheduling.controller;

import com.medidesk.scheduling.dto.request.BookAppointmentRequest;
import com.medidesk.scheduling.dto.request.ChangeStatusRequest;
import com.medidesk.scheduling.dto.request.RescheduleAppointmentRequest;
import com.medidesk.scheduling.dto.response.AppointmentResponse;
import com.medidesk.scheduling.dto.response.StatusHistoryResponse;
import com.medidesk.scheduling.enums.AppointmentStatus;
import com.medidesk.scheduling.security.AuthenticatedUser;
import com.medidesk.scheduling.service.AppointmentService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('PATIENT','RECEPTIONIST','ADMIN')")
    public ResponseEntity<AppointmentResponse> bookAppointment(
            @Valid @RequestBody BookAppointmentRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(appointmentService.bookAppointment(request, actor));
    }

    @GetMapping
    public ResponseEntity<Page<AppointmentResponse>> listAppointments(
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long doctorId,
            @PageableDefault(size = 10, sort = "slotStart", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(appointmentService.listAppointments(status, date, doctorId, pageable, actor));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AppointmentResponse> getAppointment(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(appointmentService.getAppointment(id, actor));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<AppointmentResponse> changeStatus(
            @PathVariable Long id,
            @Valid @RequestBody ChangeStatusRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(appointmentService.changeStatus(id, request, actor));
    }

    @PostMapping("/{id}/reschedule")
    @PreAuthorize("hasAnyRole('PATIENT','RECEPTIONIST','ADMIN')")
    public ResponseEntity<AppointmentResponse> reschedule(
            @PathVariable Long id,
            @Valid @RequestBody RescheduleAppointmentRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(appointmentService.reschedule(id, request, actor));
    }

    @GetMapping("/{id}/history")
    @PreAuthorize("hasAnyRole('DOCTOR','RECEPTIONIST','ADMIN')")
    public ResponseEntity<List<StatusHistoryResponse>> getHistory(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(appointmentService.getHistory(id, actor));
    }
}
