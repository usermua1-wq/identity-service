package com.devteria.identity_service.dto.request;

import com.devteria.identity_service.enums.FeeType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record FeePlanRequest(
        @NotNull(message = "FIELD_REQUIRED")
        FeeType type,
        @NotNull(message = "FIELD_REQUIRED")
        @Min(value = 0, message = "VALUE_OUT_OF_RANGE")
        Long unitPrice,
        @NotNull(message = "FIELD_REQUIRED")
        LocalDate effectiveFrom) {
}
