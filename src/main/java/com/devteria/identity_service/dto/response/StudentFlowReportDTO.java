package com.devteria.identity_service.dto.response;

import java.time.LocalDate;
import java.util.List;

/**
 * AD-12 for one month. New: students whose first enrollment at the center started in the month. Left: students whose
 * last enrollment ended in the month with none still open (a transfer is not leaving).
 */
public record StudentFlowReportDTO(String month, List<Row> newStudents, List<Row> leftStudents) {
    public record Row(String studentId, String studentCode, String studentName, LocalDate date, String classes) {
    }
}
