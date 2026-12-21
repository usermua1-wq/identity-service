package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.NotBlank;

/** A substitute teacher (dạy thay) for one session. */
public record SubstituteRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        String teacherId) {
}
