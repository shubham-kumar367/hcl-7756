package com.medidesk.auth.dto.response;

import java.math.BigDecimal;

public record InternalDoctorResponse(
        Long id,
        Long userId,
        String fullName,
        String specialization,
        BigDecimal consultationFee,
        boolean active
) {
}
