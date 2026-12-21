package com.devteria.identity_service.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.math.BigDecimal;
import java.util.List;

/** GV-08: scores for some or all students, saved together. A null score removes the student's score. */
public record ScoresRequest(
        @NotEmpty(message = "FIELD_REQUIRED")
        List<@Valid Item> items) {
    public record Item(
            @NotBlank(message = "FIELD_REQUIRED")
            String studentId,
            BigDecimal score) {
    }
}
