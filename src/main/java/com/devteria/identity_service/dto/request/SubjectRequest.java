package com.devteria.identity_service.dto.request;

import com.devteria.identity_service.enums.SubjectGrade;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** AD-03: a subject; {@code grade} (THCS/THPT) is optional and was added beyond the spec. */
public record SubjectRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        @Size(max = 100, message = "VALUE_OUT_OF_RANGE")
        String name,
        SubjectGrade grade) {
}
