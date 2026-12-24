package com.devteria.finance_service.identity;

import com.devteria.finance_service.exception.AppException;
import com.devteria.finance_service.exception.ErrorCode;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * What the identity service's /internal/billing/** answers and takes (its BillingData): change both together. Nothing
 * of it is stored here but ids.
 */
public final class IdentityData {
    private IdentityData() {
    }

    public enum EnrollmentStatus {TRIAL, ACTIVE, ON_HOLD, LEFT}

    public enum SessionType {REGULAR, MAKEUP}

    public enum SessionStatus {SCHEDULED, DONE, CANCELLED}

    /** GET /me. */
    public record Me(String id, String username, String fullName, String role, boolean mustChangePassword) {
    }

    public record Student(String id, String code, String fullName) {
    }

    /** A class or an Admin account. */
    public record Named(String id, String name) {
    }

    /** The current names of every student, class and Admin account. */
    public static final class Directory {
        private final Map<String, Student> students;
        private final Map<String, Named> classes;
        private final Map<String, Named> admins;

        public Directory(List<Student> students, List<Named> classes, List<Named> admins) {
            this.students = students.stream().collect(Collectors.toMap(Student::id, Function.identity()));
            this.classes = classes.stream().collect(Collectors.toMap(Named::id, Function.identity()));
            this.admins = admins.stream().collect(Collectors.toMap(Named::id, Function.identity()));
        }

        public Student student(String id) {
            return students.getOrDefault(id, new Student(id, "?", "?"));
        }

        /** Null for a null id. */
        public String className(String id) {
            return id == null ? null : classes.getOrDefault(id, new Named(id, "?")).name();
        }

        public void requireClass(String id) {
            if (!classes.containsKey(id)) {
                throw new AppException(ErrorCode.CLASS_NOT_FOUND);
            }
        }

        /** Null when there is no such account. */
        public String adminName(String id) {
            Named admin = admins.get(id);
            return admin == null ? null : admin.name();
        }

        public java.util.Collection<Student> students() {
            return students.values();
        }
    }

    /** The Admin's Settings screen (AD-13): the day drafts are made, days until due, days of the reminder (0: off). */
    public record Settings(int invoiceDay, int dueDays, int reminderDays) {
    }

    /** [fromDate, toDate); toDate is null while the hold lasts. */
    public record Hold(LocalDate fromDate, LocalDate toDate) {
        public boolean covers(LocalDate date) {
            return !date.isBefore(fromDate) && (toDate == null || date.isBefore(toDate));
        }
    }

    /** billableFrom: the first day fees are charged (the join day, or the day a trial became ACTIVE). */
    public record Enrollment(String id, String studentId, String classId, EnrollmentStatus status, LocalDate joinedAt,
                             LocalDate leftAt, LocalDate heldAt, LocalDate billableFrom, int discountPercent,
                             List<Hold> holds) {
    }

    public record Session(LocalDate date, LocalTime startTime, SessionType type, SessionStatus status,
                          boolean wholeClass) {
    }

    /** weekdays: one entry per weekly slot, 2 = Monday … 8 = Sunday. sessions: of the asked month and the one before. */
    public record BillingClass(String id, String name, List<Integer> weekdays, List<Session> sessions) {
    }

    /** Everything needed to bill a month; enrollments by student code, then class name. */
    public record BillingMonth(List<Enrollment> enrollments, List<BillingClass> classes) {
    }

    /** Something that happened here that the identity service keeps: exactly one of audit and notice. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Event(String id, Audit audit, Notice notice) {
    }

    /** A row of the audit log (AD-13). userId is null for a job; old and new value are JSON text. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Audit(String userId, String ip, String action, String tableName, String recordId, String oldValue,
                        String newValue, Instant at) {
    }

    /** An alert to every FAMILY account of the student. */
    public record Notice(String studentId, String type, String title, String message, String invoiceId) {
    }
}
