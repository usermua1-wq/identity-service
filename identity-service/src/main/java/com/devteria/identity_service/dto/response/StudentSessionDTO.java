package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.enums.AttendanceStatus;

/**
 * PH-04: a session in a student's week. absenceId: an active absence notice for it. makeupGuest: the student comes
 * to this session as a makeup. attendance: the saved mark, if any.
 */
public record StudentSessionDTO(SessionDTO session, String absenceId, boolean makeupGuest,
                                AttendanceStatus attendance) {
}
