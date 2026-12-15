package com.medidesk.auth.dto.response;

import com.medidesk.auth.enums.Gender;
import com.medidesk.common.enums.Role;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record UserProfileResponse(
        Long id,
        String fullName,
        String email,
        String phone,
        Role role,
        boolean active,
        LocalDateTime createdAt,
        PatientSummary patientProfile,
        DoctorSummary doctorProfile
) {
    public record PatientSummary(
            Long patientId,
            LocalDate dateOfBirth,
            Gender gender,
            String emergencyContact
    ) {
    }

    public record DoctorSummary(
            Long doctorId,
            String specialization,
            String qualification,
            Integer experienceYears,
            BigDecimal consultationFee,
            boolean active
    ) {
    }
}
