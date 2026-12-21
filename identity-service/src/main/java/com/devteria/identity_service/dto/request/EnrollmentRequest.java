package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

/** Enroll a student in a class (AD-08). trial: a trial lesson (TRIAL) instead of ACTIVE. joinedAt defaults to today. */
public record EnrollmentRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        String studentId,
        @NotBlank(message = "FIELD_REQUIRED")
        String classId,
        boolean trial,
        LocalDate joinedAt,
        @Min(value = 0, message = "VALUE_OUT_OF_RANGE")
        @Max(value = 100, message = "VALUE_OUT_OF_RANGE")
        Integer discountPercent,
        com.devteria.identity_service.enums.DiscountReason discountReason) {
}
