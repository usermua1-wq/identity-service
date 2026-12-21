package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.NotBlank;

/** Opens (or finds) the conversation with this account. */
public record ConversationRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        String userId) {
}
