package com.medidesk.auth.dto.request;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CreateDoctorRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 100, message = "Full name must not exceed 100 characters")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        @Size(max = 120, message = "Email must not exceed 120 characters")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
        String password,

        @Size(max = 20, message = "Phone must not exceed 20 characters")
        String phone,

        @NotBlank(message = "Specialization is required")
        @Size(max = 80, message = "Specialization must not exceed 80 characters")
        String specialization,

        @Size(max = 120, message = "Qualification must not exceed 120 characters")
        String qualification,

        @Min(value = 0, message = "Experience years must be non-negative")
        Integer experienceYears,

        @NotNull(message = "Consultation fee is required")
        @DecimalMin(value = "0.00", message = "Consultation fee must be non-negative")
        BigDecimal consultationFee
) {
}
