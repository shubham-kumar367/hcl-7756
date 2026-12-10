package com.medidesk.scheduling.client;

public record AuthPatientResponse(
        Long id,
        Long userId,
        String fullName,
        boolean active
) {
}
