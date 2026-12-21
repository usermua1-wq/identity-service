package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** GV-05: what was taught; the session becomes DONE. */
public record CloseSessionRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        @Size(max = 2000, message = "VALUE_OUT_OF_RANGE")
        String content) {
}
