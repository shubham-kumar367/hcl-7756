package com.medidesk.auth.dto.response;

import com.medidesk.auth.enums.Gender;

import java.time.LocalDate;

public record PatientSummaryResponse(
        Long id,
        Long userId,
        String fullName,
        String email,
        String phone,
        LocalDate dateOfBirth,
        Gender gender,
        boolean active
) {
}
