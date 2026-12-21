package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.enums.AttendanceStatus;

/** PH-07: a past session in the student's log, with what was taught, attendance and the teacher's comment. */
public record JournalEntryDTO(SessionDTO session, AttendanceStatus attendance, String comment) {
}
