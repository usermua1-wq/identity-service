package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** BR-13: an adjustment on an invoice: negative to lower it (giảm, hoàn tiền), positive to add. The reason is kept. */
public record ManualLineRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        @Size(max = 300, message = "VALUE_OUT_OF_RANGE")
        String description,
        @NotNull(message = "FIELD_REQUIRED")
        Long amount,
        @NotBlank(message = "FIELD_REQUIRED")
        @Size(max = 500, message = "VALUE_OUT_OF_RANGE")
        String reason) {
}
