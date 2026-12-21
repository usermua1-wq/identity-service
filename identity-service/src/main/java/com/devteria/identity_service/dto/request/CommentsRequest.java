package com.devteria.identity_service.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** GV-06: comments for some students, saved together. Blank content removes the student's comment. */
public record CommentsRequest(
        @NotEmpty(message = "FIELD_REQUIRED")
        List<@Valid Item> items) {
    public record Item(
            @NotBlank(message = "FIELD_REQUIRED")
            String studentId,
            @Size(max = 2000, message = "VALUE_OUT_OF_RANGE")
            String content) {
    }
}
