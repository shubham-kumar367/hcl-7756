package com.medidesk.auth.dto.response;

public record InternalContactResponse(
        Long userId,
        String fullName,
        String email,
        boolean active
) {
}
