package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record DiscountRequest(
        @NotNull(message = "FIELD_REQUIRED")
        @Min(value = 0, message = "VALUE_OUT_OF_RANGE")
        @Max(value = 100, message = "VALUE_OUT_OF_RANGE")
        Integer discountPercent,
        /** Why (AD-10): siblings, scholarship, paying ahead, other. */
        com.devteria.identity_service.enums.DiscountReason reason) {
}
