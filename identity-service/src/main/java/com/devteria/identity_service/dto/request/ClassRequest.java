package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Open a class (AD-05) from a teacher's teaching registration (since 2026-12-18): teacher, subject, level, dates and
 * the weekly schedule come from the registration; the Admin gives the name, the room and the size.
 */
public record ClassRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        String name,
        @NotBlank(message = "FIELD_REQUIRED")
        String registrationId,
        @NotBlank(message = "FIELD_REQUIRED")
        String roomId,
        @NotNull(message = "FIELD_REQUIRED")
        @Min(value = 1, message = "VALUE_OUT_OF_RANGE")
        Integer maxStudents) {
}
