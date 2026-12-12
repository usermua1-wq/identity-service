package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/** AD-06: generate sessions from the weekly schedules for [from, to]. classId: only that class. */
public record GenerateSessionsRequest(
        @NotNull(message = "FIELD_REQUIRED")
        LocalDate from,
        @NotNull(message = "FIELD_REQUIRED")
        LocalDate to,
        String classId) {
}
