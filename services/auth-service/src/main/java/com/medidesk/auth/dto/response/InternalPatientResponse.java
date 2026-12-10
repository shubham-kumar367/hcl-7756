package com.medidesk.auth.dto.response;

public record InternalPatientResponse(
        Long id,
        Long userId,
        String fullName,
        boolean active
) {
}
