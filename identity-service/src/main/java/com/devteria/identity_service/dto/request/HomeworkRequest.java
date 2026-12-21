package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** GV-07: the attachment is a link (http or https). */
public record HomeworkRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        @Size(max = 200, message = "VALUE_OUT_OF_RANGE")
        String title,
        @Size(max = 2000, message = "VALUE_OUT_OF_RANGE")
        String description,
        @Size(max = 1000, message = "VALUE_OUT_OF_RANGE")
        @Pattern(regexp = "^\\s*$|^\\s*https?://\\S+\\s*$", message = "LINK_INVALID")
        String attachment,
        @NotNull(message = "FIELD_REQUIRED")
        LocalDate dueDate,
        String sessionId) {
}
