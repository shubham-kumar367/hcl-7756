package com.medidesk.auth.controller;

import com.medidesk.auth.dto.response.InternalPatientResponse;
import com.medidesk.auth.service.PatientService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/patients")
public class InternalPatientController {

    private final PatientService patientService;

    public InternalPatientController(PatientService patientService) {
        this.patientService = patientService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<InternalPatientResponse> getInternalPatient(@PathVariable Long id) {
        return ResponseEntity.ok(patientService.getInternalPatient(id));
    }

    @GetMapping("/by-user/{userId}")
    public ResponseEntity<InternalPatientResponse> getInternalPatientByUserId(@PathVariable Long userId) {
        return ResponseEntity.ok(patientService.getInternalPatientByUserId(userId));
    }
}
