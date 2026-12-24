package com.devteria.report_service.source;

import java.time.LocalDate;

/** What the identity service's /internal/reports/** answers (its ReportData): change both together. */
public final class SourceData {
    private SourceData() {
    }

    public enum AttendanceStatus {PRESENT, LATE, ABSENT_NOTIFIED, ABSENT_UNNOTIFIED}

    public enum ClassStatus {UPCOMING, ACTIVE, CLOSED}

    public enum EnrollmentStatus {TRIAL, ACTIVE, ON_HOLD, LEFT}

    /** How many times this student got this mark in this class. */
    public record AttendanceRow(String classId, String className, String studentId, String studentCode,
                                String studentName, AttendanceStatus status, long count) {
    }

    public record ClassRow(String classId, String className, String subjectName, String teacherName,
                           ClassStatus status, int maxStudents, long trial, long active, long onHold) {
    }

    public record EnrollmentRow(String studentId, String studentCode, String studentName, String className,
                                EnrollmentStatus status, LocalDate joinedAt, LocalDate leftAt) {
    }

    public record TeacherRow(String teacherId, String fullName, long doneSessions) {
    }
}
