package com.medidesk.scheduling.client;

import java.math.BigDecimal;

public record AuthDoctorResponse(
        Long id,
        Long userId,
        String fullName,
        String specialization,
        BigDecimal consultationFee,
        boolean active
) {
}
