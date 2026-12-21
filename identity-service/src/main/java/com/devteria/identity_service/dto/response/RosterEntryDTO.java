package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.enums.AttendanceStatus;

import java.time.Instant;

/**
 * One student on a session's attendance list. guest: here for a makeup. status is the saved mark, or
 * ABSENT_NOTIFIED with prefilled=true when the family reported the absence and nothing is saved yet (BR-06).
 * status null means not marked yet.
 */
public record RosterEntryDTO(String studentId, String code, String fullName, boolean guest,
                             AttendanceStatus status, boolean prefilled, String note, String absenceReason,
                             Instant markedAt) {
}
