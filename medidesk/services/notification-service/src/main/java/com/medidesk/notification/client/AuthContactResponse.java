package com.medidesk.notification.client;

public record AuthContactResponse(
        Long userId,
        String fullName,
        String email,
        boolean active
) {
}
