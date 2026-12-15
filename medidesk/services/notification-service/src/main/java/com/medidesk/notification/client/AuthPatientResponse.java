package com.medidesk.notification.client;

public record AuthPatientResponse(
        Long id,
        Long userId,
        String fullName,
        String email,
        boolean active
) {
}
