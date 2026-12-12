package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.NotBlank;

/** AD-09: the session the student attends instead. */
public record MakeupRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        String sessionId) {
}
