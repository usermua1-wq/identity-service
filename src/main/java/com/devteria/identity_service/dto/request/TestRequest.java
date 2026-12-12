package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** GV-08: maxScore left out means app.learning.default-max-score. */
public record TestRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        @Size(max = 200, message = "VALUE_OUT_OF_RANGE")
        String name,
        @NotNull(message = "FIELD_REQUIRED")
        LocalDate date,
        BigDecimal maxScore) {
}
