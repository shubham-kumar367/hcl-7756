package com.medidesk.auth.controller;

import com.medidesk.auth.dto.response.InternalDoctorResponse;
import com.medidesk.auth.service.DoctorService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/doctors")
public class InternalDoctorController {

    private final DoctorService doctorService;

    public InternalDoctorController(DoctorService doctorService) {
        this.doctorService = doctorService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<InternalDoctorResponse> getInternalDoctor(@PathVariable Long id) {
        return ResponseEntity.ok(doctorService.getInternalDoctor(id));
    }

    @GetMapping("/by-user/{userId}")
    public ResponseEntity<InternalDoctorResponse> getInternalDoctorByUserId(@PathVariable Long userId) {
        return ResponseEntity.ok(doctorService.getInternalDoctorByUserId(userId));
    }
}
