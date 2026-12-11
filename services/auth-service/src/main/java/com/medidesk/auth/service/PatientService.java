package com.medidesk.auth.service;

import com.medidesk.auth.dto.response.InternalPatientResponse;
import com.medidesk.auth.dto.response.PatientSummaryResponse;
import com.medidesk.auth.entity.Patient;
import com.medidesk.auth.entity.User;
import com.medidesk.auth.exception.ResourceNotFoundException;
import com.medidesk.auth.repository.PatientRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PatientService {

    private final PatientRepository patientRepository;

    public PatientService(PatientRepository patientRepository) {
        this.patientRepository = patientRepository;
    }

    @Transactional(readOnly = true)
    public Page<PatientSummaryResponse> searchActivePatients(String query, Pageable pageable) {
        return patientRepository.searchActivePatients(query, pageable).map(this::toSummary);
    }

    @Transactional(readOnly = true)
    public InternalPatientResponse getInternalPatient(Long id) {
        Patient patient = patientRepository.findWithUserById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found with id: " + id));
        return toInternal(patient);
    }

    @Transactional(readOnly = true)
    public InternalPatientResponse getInternalPatientByUserId(Long userId) {
        Patient patient = patientRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found for userId: " + userId));
        return toInternal(patient);
    }

    private InternalPatientResponse toInternal(Patient patient) {
        User user = patient.getUser();
        return new InternalPatientResponse(
                patient.getId(),
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                Boolean.TRUE.equals(user.getActive())
        );
    }

    private PatientSummaryResponse toSummary(Patient patient) {
        User user = patient.getUser();
        return new PatientSummaryResponse(
                patient.getId(),
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                patient.getDateOfBirth(),
                patient.getGender(),
                Boolean.TRUE.equals(user.getActive())
        );
    }
}
