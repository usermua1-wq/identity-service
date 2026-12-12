package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.enums.ClassStatus;

import java.util.List;

/** AD-12: seats in each class not closed. Trial and studying take a seat; on hold doesn't (BR-03). */
public record ClassOccupancyReportDTO(List<Row> classes, long seated, long capacity) {
    public record Row(String classId, String className, String subjectName, String teacherName, ClassStatus status,
                      int maxStudents, long trial, long active, long onHold, long seated, long free) {
    }
}
