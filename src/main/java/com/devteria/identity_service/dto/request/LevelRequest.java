package com.devteria.identity_service.dto.request;

import com.devteria.identity_service.enums.SubjectGrade;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** AD-03: a level; {@code grade} (THCS/THPT, optional, beyond the spec) picks which subjects its classes may take. */
public record LevelRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        @Size(max = 100, message = "VALUE_OUT_OF_RANGE")
        String name,
        SubjectGrade grade) {
}
