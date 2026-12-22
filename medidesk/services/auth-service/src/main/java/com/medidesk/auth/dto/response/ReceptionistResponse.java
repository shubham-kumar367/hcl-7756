package com.medidesk.auth.dto.response;

import java.time.LocalDateTime;

public record ReceptionistResponse(
        Long id,
        String fullName,
        String email,
        String phone,
        boolean active,
        LocalDateTime createdAt
) {
}
