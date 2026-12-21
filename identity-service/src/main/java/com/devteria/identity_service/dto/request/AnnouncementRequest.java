package com.devteria.identity_service.dto.request;

import com.devteria.identity_service.enums.AnnouncementAudience;
import com.devteria.identity_service.enums.AnnouncementScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/**
 * AD-11 / GV-09. scopeRef is the class id (CLASS) or subject id (SUBJECT); audience is for ALL. A teacher may only
 * use CLASS with one of their classes. scheduledAt null or past: send at once.
 */
public record AnnouncementRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        @Size(max = 200, message = "VALUE_OUT_OF_RANGE")
        String title,
        @NotBlank(message = "FIELD_REQUIRED")
        @Size(max = 5000, message = "VALUE_OUT_OF_RANGE")
        String content,
        @Size(max = 1000, message = "VALUE_OUT_OF_RANGE")
        @Pattern(regexp = "^\\s*$|^\\s*https?://\\S+\\s*$", message = "LINK_INVALID")
        String attachment,
        @NotNull(message = "FIELD_REQUIRED")
        AnnouncementScope scope,
        String scopeRef,
        AnnouncementAudience audience,
        boolean requireAck,
        Instant scheduledAt) {
}
