package com.devteria.identity_service.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

/** Open or edit a class (AD-05). */
public record ClassRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        String name,
        @NotBlank(message = "FIELD_REQUIRED")
        String subjectId,
        @NotBlank(message = "FIELD_REQUIRED")
        String levelId,
        @NotBlank(message = "FIELD_REQUIRED")
        String teacherId,
        @NotBlank(message = "FIELD_REQUIRED")
        String roomId,
        @NotNull(message = "FIELD_REQUIRED")
        LocalDate startDate,
        @NotNull(message = "FIELD_REQUIRED")
        LocalDate endDate,
        @NotNull(message = "FIELD_REQUIRED")
        @Min(value = 1, message = "VALUE_OUT_OF_RANGE")
        Integer maxStudents,
        @NotEmpty(message = "SCHEDULE_INVALID")
        List<@Valid ScheduleSlotRequest> schedules) {
}
