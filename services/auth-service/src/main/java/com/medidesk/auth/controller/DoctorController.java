package com.medidesk.auth.controller;

import com.medidesk.auth.dto.request.CreateDoctorRequest;
import com.medidesk.auth.dto.request.UpdateDoctorRequest;
import com.medidesk.auth.dto.response.DoctorResponse;
import com.medidesk.auth.service.DoctorService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
public class DoctorController {

    private final DoctorService doctorService;

    public DoctorController(DoctorService doctorService) {
        this.doctorService = doctorService;
    }

    @GetMapping("/api/doctors")
    public ResponseEntity<Page<DoctorResponse>> searchDoctors(
            @RequestParam(required = false) String specialization,
            @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return ResponseEntity.ok(doctorService.searchDoctors(specialization, true, pageable));
    }

    @GetMapping("/api/admin/doctors")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Page<DoctorResponse>> listAllDoctorsForAdmin(
            @RequestParam(required = false) String specialization,
            @RequestParam(defaultValue = "false") boolean activeOnly,
            @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return ResponseEntity.ok(doctorService.searchDoctors(specialization, activeOnly, pageable));
    }

    @GetMapping("/api/doctors/{id}")
    public ResponseEntity<DoctorResponse> getDoctor(@PathVariable Long id) {
        return ResponseEntity.ok(doctorService.getDoctorById(id));
    }

    @PostMapping("/api/admin/doctors")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DoctorResponse> createDoctor(@Valid @RequestBody CreateDoctorRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(doctorService.createDoctor(request));
    }

    @PutMapping("/api/admin/doctors/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DoctorResponse> updateDoctor(@PathVariable Long id,
                                                       @Valid @RequestBody UpdateDoctorRequest request) {
        return ResponseEntity.ok(doctorService.updateDoctor(id, request));
    }
}
