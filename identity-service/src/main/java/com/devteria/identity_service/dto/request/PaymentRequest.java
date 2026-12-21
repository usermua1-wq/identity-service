package com.devteria.identity_service.dto.request;

import com.devteria.identity_service.enums.PaymentMethod;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** paidAt: when the money came in; leave out for now. */
public record PaymentRequest(
        @NotNull(message = "FIELD_REQUIRED")
        @Min(value = 1, message = "AMOUNT_INVALID")
        Long amount,
        @NotNull(message = "FIELD_REQUIRED")
        PaymentMethod method,
        Instant paidAt,
        @Size(max = 500, message = "VALUE_OUT_OF_RANGE")
        String note) {
}
