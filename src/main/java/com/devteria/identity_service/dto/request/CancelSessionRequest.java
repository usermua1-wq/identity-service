package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.Size;

public record CancelSessionRequest(
        @Size(max = 500, message = "VALUE_OUT_OF_RANGE")
        String reason) {
}
