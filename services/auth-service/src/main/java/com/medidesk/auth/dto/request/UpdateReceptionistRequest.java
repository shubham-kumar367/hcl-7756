package com.medidesk.auth.dto.request;

import jakarta.validation.constraints.Size;

public record UpdateReceptionistRequest(
        @Size(max = 100, message = "Full name must not exceed 100 characters")
        String fullName,

        @Size(max = 20, message = "Phone must not exceed 20 characters")
        String phone,

        Boolean active
) {
}
