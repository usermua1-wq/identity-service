package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** PH-06: report one or more sessions the student will miss. */
public record AbsenceRequest(
        @NotEmpty(message = "FIELD_REQUIRED")
        List<String> sessionIds,
        @Size(max = 500, message = "VALUE_OUT_OF_RANGE")
        String reason) {
}
