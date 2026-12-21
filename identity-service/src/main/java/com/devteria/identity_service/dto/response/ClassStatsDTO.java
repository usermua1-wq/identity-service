package com.devteria.identity_service.dto.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * GV-11: a teacher's view of one class for a month. tests are oldest first; each student's scores line up with
 * them (null: no score). sessionsTaught counts the teacher's DONE sessions in the month across all classes.
 */
public record ClassStatsDTO(String classId, String className, String month, long sessionsTaught,
                            int frequentAbsences, List<TestDTO> tests, List<Row> students) {
    public record Row(String studentId, String code, String fullName, List<BigDecimal> scores, int absences,
                      boolean absentOften) {
    }
}
