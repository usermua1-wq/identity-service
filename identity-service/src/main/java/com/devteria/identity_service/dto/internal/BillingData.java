package com.devteria.identity_service.dto.internal;

import com.devteria.identity_service.enums.EnrollmentStatus;
import com.devteria.identity_service.enums.NotificationType;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.enums.SessionStatus;
import com.devteria.identity_service.enums.SessionType;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** What finance-service reads and sends under /internal/billing. It has its own copy (IdentityData): change both together. */
public final class BillingData {
    private BillingData() {
    }

    public record Student(String id, String code, String fullName) {
    }

    public record Named(String id, String name) {
    }

    /** The name of every student, class and Admin account. */
    public record Directory(List<Student> students, List<Named> classes, List<Named> admins) {
    }

    /** The fee parameters of the Settings screen (AD-13). */
    public record Settings(int invoiceDay, int dueDays, int reminderDays) {
    }

    public record Hold(LocalDate fromDate, LocalDate toDate) {
    }

    public record Enrollment(String id, String studentId, String classId, EnrollmentStatus status, LocalDate joinedAt,
                             LocalDate leftAt, LocalDate heldAt, LocalDate billableFrom, int discountPercent,
                             List<Hold> holds) {
    }

    public record Session(LocalDate date, LocalTime startTime, SessionType type, SessionStatus status,
                          boolean wholeClass) {
    }

    /** weekdays: one entry per weekly slot, 2 = Monday … 8 = Sunday. */
    public record BillingClass(String id, String name, List<Integer> weekdays, List<Session> sessions) {
    }

    /** Enrollments that could be charged in the month or the one before, with their classes' sessions in both. */
    public record BillingMonth(List<Enrollment> enrollments, List<BillingClass> classes) {
    }

    public record Events(List<Event> events) {
    }

    /** Exactly one of audit and notice. id: the same event may come twice. */
    public record Event(String id, Audit audit, Notice notice) {
    }

    /** oldValue and newValue are JSON text already. */
    public record Audit(String userId, String ip, AuditAction action, String tableName, String recordId,
                        String oldValue, String newValue, Instant at) {
    }

    public record Notice(String studentId, NotificationType type, String title, String message, String invoiceId) {
    }
}
