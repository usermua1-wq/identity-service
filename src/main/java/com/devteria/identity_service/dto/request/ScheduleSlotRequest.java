package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

/** weekday: 2 = Monday ... 8 = Sunday. Times as "18:00". */
public record ScheduleSlotRequest(
        @NotNull(message = "FIELD_REQUIRED")
        @Min(value = 2, message = "SCHEDULE_INVALID")
        @Max(value = 8, message = "SCHEDULE_INVALID")
        Integer weekday,
        @NotNull(message = "FIELD_REQUIRED")
        LocalTime startTime,
        @NotNull(message = "FIELD_REQUIRED")
        LocalTime endTime) {
}
