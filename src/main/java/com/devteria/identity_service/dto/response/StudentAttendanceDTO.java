package com.devteria.identity_service.dto.response;

import java.util.List;

/** PH-05: one month of a student's attendance: every marked session, and the totals. month is "yyyy-MM". */
public record StudentAttendanceDTO(String month, AttendanceCounts totals, List<AttendanceRecordDTO> records) {
}
