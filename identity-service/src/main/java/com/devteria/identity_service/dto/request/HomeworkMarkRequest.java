package com.devteria.identity_service.dto.request;

import com.devteria.identity_service.enums.HomeworkStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/** GV-07: marks for some or all students; score out of 10 is optional. */
public record HomeworkMarkRequest(
        @NotEmpty(message = "FIELD_REQUIRED")
        List<@Valid Item> items) {
    public record Item(
            @NotBlank(message = "FIELD_REQUIRED")
            String studentId,
            @NotNull(message = "FIELD_REQUIRED")
            HomeworkStatus status,
            BigDecimal score,
            @Size(max = 1000, message = "VALUE_OUT_OF_RANGE")
            String comment) {
    }
}
