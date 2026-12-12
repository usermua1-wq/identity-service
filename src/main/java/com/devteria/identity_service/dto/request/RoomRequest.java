package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RoomRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        @Size(max = 100, message = "VALUE_OUT_OF_RANGE")
        String name,
        @NotNull(message = "FIELD_REQUIRED")
        @Min(value = 1, message = "VALUE_OUT_OF_RANGE")
        @Max(value = 1000, message = "VALUE_OUT_OF_RANGE")
        Integer capacity) {
}
