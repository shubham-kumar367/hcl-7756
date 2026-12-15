package com.medidesk.auth.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UpdateDoctorRequest(
        @Size(max = 100, message = "Full name must not exceed 100 characters")
        String fullName,

        @Size(max = 20, message = "Phone must not exceed 20 characters")
        String phone,

        @Size(max = 80, message = "Specialization must not exceed 80 characters")
        String specialization,

        @Size(max = 120, message = "Qualification must not exceed 120 characters")
        String qualification,

        @Min(value = 0, message = "Experience years must be non-negative")
        Integer experienceYears,

        @DecimalMin(value = "0.00", message = "Consultation fee must be non-negative")
        BigDecimal consultationFee,

        Boolean active
) {
}
