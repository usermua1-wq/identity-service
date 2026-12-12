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

    public record SubjectSnapshot(String id, String name) {
        public static SubjectSnapshot of(Subject subject) {
            return new SubjectSnapshot(subject.getId(), subject.getName());
        }
    }

    public record LevelSnapshot(String id, String name) {
        public static LevelSnapshot of(Level level) {
            return new LevelSnapshot(level.getId(), level.getName());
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

    public record StudentSnapshot(String id, String code, String fullName, LocalDate dob, String school,
                                  String schoolGrade, String parentName, String parentPhone, String note,
                                  StudentStatus status) {
        public static StudentSnapshot of(Student s) {
            return new StudentSnapshot(s.getId(), s.getCode(), s.getFullName(), s.getDob(), s.getSchool(),
                    s.getSchoolGrade(), s.getParentName(), s.getParentPhone(), s.getNote(), s.getStatus());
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
}
