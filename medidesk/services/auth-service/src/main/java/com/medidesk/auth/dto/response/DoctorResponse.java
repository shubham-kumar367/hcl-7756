package com.medidesk.auth.dto.response;

import java.math.BigDecimal;

public record DoctorResponse(
        Long id,
        Long userId,
        String fullName,
        String email,
        String phone,
        String specialization,
        String qualification,
        Integer experienceYears,
        BigDecimal consultationFee,
        boolean active
) {
}
