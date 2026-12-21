package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

/** Move a session (dời buổi). roomId: leave out to keep the room. */
public record RescheduleRequest(
        @NotNull(message = "FIELD_REQUIRED")
        LocalDate date,
        @NotNull(message = "FIELD_REQUIRED")
        LocalTime startTime,
        @NotNull(message = "FIELD_REQUIRED")
        LocalTime endTime,
        String roomId,
        @Size(max = 500, message = "VALUE_OUT_OF_RANGE")
        String reason) {
}
