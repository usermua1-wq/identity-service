package com.devteria.identity_service.dto.response;

import java.time.LocalDate;
import java.util.List;

/** AD-12: attendance rate by class and by student over [from, to]. */
public record AttendanceReportDTO(LocalDate from, LocalDate to, List<Row> classes, List<Row> students) {
    /** A class or a student. For a student row, detail is the student code. */
    public record Row(String id, String name, String detail, AttendanceCounts counts) {
    }
}
