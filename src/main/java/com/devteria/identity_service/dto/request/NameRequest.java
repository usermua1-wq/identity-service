package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A subject or a level (AD-03). */
public record NameRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        @Size(max = 100, message = "VALUE_OUT_OF_RANGE")
        String name) {
}
