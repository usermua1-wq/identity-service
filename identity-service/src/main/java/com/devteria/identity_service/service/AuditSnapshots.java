package com.devteria.identity_service.service;

import com.devteria.identity_service.entity.*;
import com.devteria.identity_service.enums.EnrollmentStatus;
import com.devteria.identity_service.enums.StudentStatus;
import com.devteria.identity_service.enums.TeacherStatus;
import com.devteria.identity_service.enums.TeacherType;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** What the audit log records about each phase 2 entity: plain values and ids, never the entity itself. */
public final class AuditSnapshots {
    private AuditSnapshots() {
    }

    public record SubjectSnapshot(String id, String name, String grade) {
        public static SubjectSnapshot of(Subject subject) {
            return new SubjectSnapshot(subject.getId(), subject.getName(),
                    subject.getGrade() == null ? null : subject.getGrade().name());
        }
    }

    public record TeachingRegistrationSnapshot(String id, String teacherId, String levelId, String subjectId,
                                               LocalTime startTime, LocalTime endTime, List<Integer> weekdays,
                                               LocalDate startDate, LocalDate endDate, String classId) {
        public static TeachingRegistrationSnapshot of(TeachingRegistration r) {
            return new TeachingRegistrationSnapshot(r.getId(), r.getTeacher().getId(), r.getLevel().getId(),
                    r.getSubject().getId(), r.getStartTime(), r.getEndTime(), List.copyOf(r.getWeekdays()),
                    r.getStartDate(), r.getEndDate(), r.getClazz() == null ? null : r.getClazz().getId());
        }
    }

    public record LevelSnapshot(String id, String name, String grade) {
        public static LevelSnapshot of(Level level) {
            return new LevelSnapshot(level.getId(), level.getName(),
                    level.getGrade() == null ? null : level.getGrade().name());
        }
    }

    public record SchoolSnapshot(String id, String name) {
        public static SchoolSnapshot of(School school) {
            return new SchoolSnapshot(school.getId(), school.getName());
        }
    }

    public record RoomSnapshot(String id, String name, int capacity) {
        public static RoomSnapshot of(Room room) {
            return new RoomSnapshot(room.getId(), room.getName(), room.getCapacity());
        }
    }

    public record TeacherSnapshot(String id, String userId, List<String> subjectIds, TeacherType type,
                                  TeacherStatus status) {
        public static TeacherSnapshot of(Teacher teacher) {
            return new TeacherSnapshot(teacher.getId(), teacher.getUser().getId(),
                    teacher.getSubjects().stream().map(Subject::getId).sorted().toList(),
                    teacher.getType(), teacher.getStatus());
        }
    }

    public record StudentSnapshot(String id, String code, String fullName, LocalDate dob, String schoolId,
                                  String schoolGrade, String levelId, String parentName, String parentPhone,
                                  String note, StudentStatus status) {
        public static StudentSnapshot of(Student s) {
            return new StudentSnapshot(s.getId(), s.getCode(), s.getFullName(), s.getDob(),
                    s.getSchool() == null ? null : s.getSchool().getId(),
                    s.getSchoolGrade(), s.getLevel() == null ? null : s.getLevel().getId(),
                    s.getParentName(), s.getParentPhone(), s.getNote(), s.getStatus());
        }
    }

    public record AccountStudentSnapshot(String userId, String studentId) {
    }

    public record SlotSnapshot(int weekday, LocalTime startTime, LocalTime endTime) {
    }

    public record ClassSnapshot(String id, String name, String subjectId, String levelId, String teacherId,
                                String roomId, LocalDate startDate, LocalDate endDate, int maxStudents,
                                boolean closed, List<SlotSnapshot> schedules) {
        public static ClassSnapshot of(Clazz c) {
            return new ClassSnapshot(c.getId(), c.getName(), c.getSubject().getId(), c.getLevel().getId(),
                    c.getTeacher().getId(), c.getRoom().getId(), c.getStartDate(), c.getEndDate(),
                    c.getMaxStudents(), c.isClosed(),
                    c.getSchedules().stream()
                            .map(s -> new SlotSnapshot(s.getWeekday(), s.getStartTime(), s.getEndTime()))
                            .toList());
        }
    }

    public record EnrollmentSnapshot(String id, String studentId, String classId, LocalDate joinedAt,
                                     LocalDate leftAt, EnrollmentStatus status, int discountPercent,
                                     String transferredFromId) {
        public static EnrollmentSnapshot of(Enrollment e) {
            return new EnrollmentSnapshot(e.getId(), e.getStudent().getId(), e.getClazz().getId(), e.getJoinedAt(),
                    e.getLeftAt(), e.getStatus(), e.getDiscountPercent(), e.getTransferredFromId());
        }
    }

    public record SessionSnapshot(String id, String classId, LocalDate date, LocalTime startTime, LocalTime endTime,
                                  String roomId, String teacherId, com.devteria.identity_service.enums.SessionType type,
                                  com.devteria.identity_service.enums.SessionStatus status, boolean wholeClass,
                                  String content, String note) {
        public static SessionSnapshot of(Session s) {
            return new SessionSnapshot(s.getId(), s.getClazz().getId(), s.getDate(), s.getStartTime(), s.getEndTime(),
                    s.getRoom().getId(), s.getTeacher().getId(), s.getType(), s.getStatus(), s.isWholeClass(),
                    s.getContent(), s.getNote());
        }
    }

    public record AttendanceSnapshot(String id, String sessionId, String studentId,
                                     com.devteria.identity_service.enums.AttendanceStatus status, String note,
                                     String markedBy) {
        public static AttendanceSnapshot of(Attendance a) {
            return new AttendanceSnapshot(a.getId(), a.getSession().getId(), a.getStudent().getId(), a.getStatus(),
                    a.getNote(), a.getMarkedBy());
        }
    }

    public record AbsenceSnapshot(String id, String studentId, String sessionId, String reason,
                                  String makeupSessionId, com.devteria.identity_service.enums.AbsenceStatus status) {
        public static AbsenceSnapshot of(AbsenceNotice n) {
            return new AbsenceSnapshot(n.getId(), n.getStudent().getId(), n.getSession().getId(), n.getReason(),
                    n.getMakeupSession() == null ? null : n.getMakeupSession().getId(), n.getStatus());
        }
    }

    // ----- Phase 4 -----

    public record FeePlanSnapshot(String id, String classId, com.devteria.identity_service.enums.FeeType type,
                                  long unitPrice, LocalDate effectiveFrom) {
        public static FeePlanSnapshot of(FeePlan p) {
            return new FeePlanSnapshot(p.getId(), p.getClazz().getId(), p.getType(), p.getUnitPrice(), p.getEffectiveFrom());
        }
    }

    public record InvoiceLineSnapshot(com.devteria.identity_service.enums.InvoiceLineKind kind, String enrollmentId,
                                      String period, String description, int billableSessions, long unitPrice,
                                      long amount, long discount, String reason) {
        public static InvoiceLineSnapshot of(InvoiceLine l) {
            return new InvoiceLineSnapshot(l.getKind(), l.getEnrollment() == null ? null : l.getEnrollment().getId(),
                    l.getPeriod(), l.getDescription(), l.getBillableSessions(), l.getUnitPrice(), l.getAmount(),
                    l.getDiscount(), l.getReason());
        }
    }

    public record InvoiceSnapshot(String id, String code, String studentId, String period, long total, long discount,
                                  long previousDebt, long amountDue, long paidAmount, LocalDate dueDate,
                                  com.devteria.identity_service.enums.InvoiceStatus status, String carriedToId,
                                  String voidReason, List<InvoiceLineSnapshot> lines) {
        public static InvoiceSnapshot of(Invoice i) {
            return new InvoiceSnapshot(i.getId(), i.getCode(), i.getStudent().getId(), i.getPeriod(), i.getTotal(),
                    i.getDiscount(), i.getPreviousDebt(), i.getAmountDue(), i.getPaidAmount(), i.getDueDate(),
                    i.getStatus(), i.getCarriedToId(), i.getVoidReason(),
                    i.getLines().stream().map(InvoiceLineSnapshot::of).toList());
        }
    }

    public record PaymentSnapshot(String id, String code, String invoiceId, long amount,
                                  com.devteria.identity_service.enums.PaymentMethod method, java.time.Instant paidAt,
                                  String receivedBy, String note) {
        public static PaymentSnapshot of(Payment p) {
            return new PaymentSnapshot(p.getId(), p.getCode(), p.getInvoice().getId(), p.getAmount(), p.getMethod(),
                    p.getPaidAt(), p.getReceivedBy(), p.getNote());
        }
    }

    // ----- Phase 5 -----

    public record CommentSnapshot(String id, com.devteria.identity_service.enums.CommentType type, String classId,
                                  String sessionId, String studentId, String teacherId, String period, String content) {
        public static CommentSnapshot of(Comment c) {
            return new CommentSnapshot(c.getId(), c.getType(), c.getClazz().getId(),
                    c.getSession() == null ? null : c.getSession().getId(), c.getStudent().getId(),
                    c.getTeacher().getId(), c.getPeriod(), c.getContent());
        }
    }

    public record HomeworkSnapshot(String id, String classId, String sessionId, String title, String description,
                                   String attachment, LocalDate dueDate, String teacherId) {
        public static HomeworkSnapshot of(Homework h) {
            return new HomeworkSnapshot(h.getId(), h.getClazz().getId(),
                    h.getSession() == null ? null : h.getSession().getId(), h.getTitle(), h.getDescription(),
                    h.getAttachment(), h.getDueDate(), h.getTeacher().getId());
        }
    }

    public record HomeworkResultSnapshot(String id, String homeworkId, String studentId,
                                         com.devteria.identity_service.enums.HomeworkStatus status,
                                         java.math.BigDecimal score, String comment) {
        public static HomeworkResultSnapshot of(HomeworkResult r) {
            return new HomeworkResultSnapshot(r.getId(), r.getHomework().getId(), r.getStudent().getId(), r.getStatus(),
                    r.getScore(), r.getComment());
        }
    }

    public record AnnouncementSnapshot(String id, String title, String scope, String scopeRef, String audience,
                                       boolean requireAck, java.time.Instant scheduledAt, String status,
                                       int recipientCount) {
        public static AnnouncementSnapshot of(com.devteria.identity_service.entity.Announcement a) {
            return new AnnouncementSnapshot(a.getId(), a.getTitle(), String.valueOf(a.getScope()), a.getScopeRef(),
                    a.getAudience() == null ? null : a.getAudience().name(), a.isRequireAck(), a.getScheduledAt(),
                    String.valueOf(a.getStatus()), a.getRecipientCount());
        }
    }

    public record ClassTestSnapshot(String id, String classId, String name, LocalDate date,
                                    java.math.BigDecimal maxScore, boolean published, String teacherId) {
        public static ClassTestSnapshot of(ClassTest t) {
            return new ClassTestSnapshot(t.getId(), t.getClazz().getId(), t.getName(), t.getDate(), t.getMaxScore(),
                    t.isPublished(), t.getTeacher().getId());
        }
    }

    public record TestScoreSnapshot(String id, String testId, String studentId, java.math.BigDecimal score,
                                    boolean published) {
        public static TestScoreSnapshot of(TestScore s) {
            return new TestScoreSnapshot(s.getId(), s.getTest().getId(), s.getStudent().getId(), s.getScore(),
                    s.getTest().isPublished());
        }
    }
}
