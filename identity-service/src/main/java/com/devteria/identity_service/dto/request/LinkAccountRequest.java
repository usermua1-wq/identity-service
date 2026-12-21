package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.NotBlank;

/** Link an existing FAMILY account to a student (AD-02). */
public record LinkAccountRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        String userId) {
}
