package com.medidesk.scheduling.dto.response;

import java.math.BigDecimal;
import java.util.Map;

public record DoctorRatingResponse(
        Long doctorId,
        BigDecimal averageRating,
        int ratingCount,
        Map<Integer, Integer> distribution
) {
}
