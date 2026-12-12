package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

/** Move a student to another class (AD-08). date defaults to today: the old enrollment ends and the new one starts. */
public record TransferRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        String toClassId,
        LocalDate date) {
}
