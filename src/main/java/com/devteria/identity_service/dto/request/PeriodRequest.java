package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** A billing month, "yyyy-MM". */
public record PeriodRequest(
        @NotNull(message = "FIELD_REQUIRED")
        @Pattern(regexp = "\\d{4}-(0[1-9]|1[0-2])", message = "PERIOD_INVALID")
        String period) {
}
