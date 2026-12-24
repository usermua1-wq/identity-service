package com.devteria.identity_service.dto.internal;

import com.devteria.identity_service.enums.AttendanceStatus;
import com.devteria.identity_service.enums.ClassStatus;
import com.devteria.identity_service.enums.EnrollmentStatus;

import java.time.LocalDate;

/** Rows report-service builds the AD-12 reports from. report-service has its own copy: change both together. */
public final class ReportData {
    private ReportData() {
    }

    /** How many times this student got this mark in this class. */
    public record AttendanceRow(String classId, String className, String studentId, String studentCode,
                                String studentName, AttendanceStatus status, long count) {
    }

    /** A class that isn't closed, with its current students by status. */
    public record ClassRow(String classId, String className, String subjectName, String teacherName,
                           ClassStatus status, int maxStudents, long trial, long active, long onHold) {
    }

    public record EnrollmentRow(String studentId, String studentCode, String studentName, String className,
                                EnrollmentStatus status, LocalDate joinedAt, LocalDate leftAt) {
    }

    public record TeacherRow(String teacherId, String fullName, long doneSessions) {
    }
}
