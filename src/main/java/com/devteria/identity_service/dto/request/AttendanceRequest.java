package com.devteria.identity_service.dto.request;

import com.devteria.identity_service.enums.AttendanceStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** GV-04: marks for some or all students of a session, saved together. */
public record AttendanceRequest(
        @NotEmpty(message = "FIELD_REQUIRED")
        List<@Valid Item> items) {
    public record Item(
            @NotBlank(message = "FIELD_REQUIRED")
            String studentId,
            @NotNull(message = "FIELD_REQUIRED")
            AttendanceStatus status,
            @Size(max = 500, message = "VALUE_OUT_OF_RANGE")
            String note) {
    }
}
