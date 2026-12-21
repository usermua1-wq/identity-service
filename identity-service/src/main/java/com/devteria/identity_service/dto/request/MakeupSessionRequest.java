package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * A MAKEUP session for a class. wholeClass: everyone in the class attends; otherwise only students the Admin
 * assigns to it from their absence notices. roomId and teacherId default to the class's.
 */
public record MakeupSessionRequest(
        @NotNull(message = "FIELD_REQUIRED")
        LocalDate date,
        @NotNull(message = "FIELD_REQUIRED")
        LocalTime startTime,
        @NotNull(message = "FIELD_REQUIRED")
        LocalTime endTime,
        String roomId,
        String teacherId,
        boolean wholeClass) {
}
