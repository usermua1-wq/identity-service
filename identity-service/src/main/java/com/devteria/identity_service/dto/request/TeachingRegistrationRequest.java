package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Register teaching time. {@code teacherId} is used only when the Admin registers for a teacher; a teacher always
 * registers for themselves. Each weekday is one session a week.
 */
public record TeachingRegistrationRequest(
        String teacherId,
        @NotBlank(message = "FIELD_REQUIRED")
        String levelId,
        @NotBlank(message = "FIELD_REQUIRED")
        String subjectId,
        @NotNull(message = "FIELD_REQUIRED")
        LocalTime startTime,
        @NotNull(message = "FIELD_REQUIRED")
        LocalTime endTime,
        @NotEmpty(message = "SCHEDULE_INVALID")
        List<Integer> weekdays,
        @NotNull(message = "FIELD_REQUIRED")
        LocalDate startDate,
        @NotNull(message = "FIELD_REQUIRED")
        LocalDate endDate) {
}
