package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Edit a class: its times come from its teaching registration, so only the name, the room and the size change. */
public record ClassUpdateRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        String name,
        @NotBlank(message = "FIELD_REQUIRED")
        String roomId,
        @NotNull(message = "FIELD_REQUIRED")
        @Min(value = 1, message = "VALUE_OUT_OF_RANGE")
        Integer maxStudents) {
}
