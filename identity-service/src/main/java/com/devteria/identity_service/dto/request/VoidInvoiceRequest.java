package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VoidInvoiceRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        @Size(max = 500, message = "VALUE_OUT_OF_RANGE")
        String reason) {
}
