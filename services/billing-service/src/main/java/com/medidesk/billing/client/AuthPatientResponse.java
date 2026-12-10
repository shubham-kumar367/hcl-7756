package com.medidesk.billing.client;

public record AuthPatientResponse(
        Long id,
        Long userId,
        String fullName,
        boolean active
) {
}
