package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.request.*;
import com.devteria.identity_service.dto.response.RosterEntryDTO;
import com.devteria.identity_service.dto.response.SessionDTO;
import com.devteria.identity_service.dto.response.SessionDetailDTO;
import com.devteria.identity_service.entity.*;
import com.devteria.identity_service.enums.*;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.*;
import com.devteria.identity_service.security.CurrentUserProvider;
import com.devteria.identity_service.service.AuditSnapshots.AttendanceSnapshot;
import com.devteria.identity_service.service.AuditSnapshots.SessionSnapshot;
import com.devteria.identity_service.util.Texts;
import jakarta.persistence.criteria.Predicate;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Phase 3 sessions: the Admin's changes (AD-06), the teacher's schedule (GV-01/02), attendance (GV-04, BR-05,
 * BR-08) and closing a session with its content (GV-05). Each method states its role.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SessionService {
    private static final Sort CHRONOLOGICAL = Sort.by("date", "startTime");
    private static final long MAX_RANGE_DAYS = 366;

    SessionRepository sessionRepository;
    AttendanceRepository attendanceRepository;
    ClassRepository classRepository;
    TeacherRepository teacherRepository;
    RoomRepository roomRepository;
    Rosters rosters;
    SessionRules sessionRules;
    SessionGenerator sessionGenerator;
    NotificationService notificationService;
    AuditService auditService;
    RowLocks rowLocks;
    CurrentUserProvider currentUserProvider;
    SettingsService settingsService;
    Clock clock;

    // ----- Lists and details -----

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<SessionDTO> getSessions(LocalDate from, LocalDate to, String classId, String teacherId, String roomId) {
        checkRange(from, to);
        Specification<Session> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.between(root.get("date"), from, to));
            if (Texts.trimToNull(classId) != null) p.add(cb.equal(root.get("clazz").get("id"), classId));
            if (Texts.trimToNull(teacherId) != null) p.add(cb.equal(root.get("teacher").get("id"), teacherId));
            if (Texts.trimToNull(roomId) != null) p.add(cb.equal(root.get("room").get("id"), roomId));
            return cb.and(p.toArray(Predicate[]::new));
        };
        return sessionRepository.findAll(spec, CHRONOLOGICAL).stream().map(SessionDTO::of).toList();
    }

    /** GV-01/02: sessions the teacher teaches (including as a substitute) and sessions of their classes. */
    @PreAuthorize("hasRole('TEACHER')")
    @Transactional(readOnly = true)
    public List<SessionDTO> getMySessions(LocalDate from, LocalDate to) {
        checkRange(from, to);
        String userId = currentUserProvider.getCurrentUser().getId();
        Specification<Session> spec = (root, query, cb) -> cb.and(
                cb.between(root.get("date"), from, to),
                cb.or(cb.equal(root.get("teacher").get("user").get("id"), userId),
                        cb.equal(root.get("clazz").get("teacher").get("user").get("id"), userId)));
        return sessionRepository.findAll(spec, CHRONOLOGICAL).stream().map(SessionDTO::of).toList();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public SessionDetailDTO getSessionForAdmin(String sessionId) {
        Session session = findSession(sessionId);
        boolean canMark = session.getStatus() != SessionStatus.CANCELLED && hasStarted(session);
        return detail(session, canMark, null);
    }

    /** The session's teacher, or the class's own teacher (who sees a substituted session but can't mark it). */
    @PreAuthorize("hasRole('TEACHER')")
    @Transactional(readOnly = true)
    public SessionDetailDTO getSessionForTeacher(String sessionId) {
        Session session = findSession(sessionId);
        String userId = currentUserProvider.getCurrentUser().getId();
        boolean teachesIt = session.getTeacher().getUser().getId().equals(userId);
        if (!teachesIt && !session.getClazz().getTeacher().getUser().getId().equals(userId)) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        Instant until = editableUntil(session);
        boolean canMark = teachesIt && session.getStatus() != SessionStatus.CANCELLED && hasStarted(session)
                && !clock.instant().isAfter(until);
        return detail(session, canMark, until);
    }

    // ----- Attendance (GV-04) -----

    /** BR-05: only the session's teacher (or substitute), and only until the edit window after the end closes. */
    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public SessionDetailDTO markAsTeacher(String sessionId, AttendanceRequest request) {
        Session session = lockSession(sessionId);
        User me = currentUserProvider.getCurrentUser();
        requireSessionTeacher(session, me);
        if (clock.instant().isAfter(editableUntil(session))) {
            throw new AppException(ErrorCode.ATTENDANCE_LOCKED);
        }
        mark(session, request, me);
        return detail(session, true, editableUntil(session));
    }

    /** The Admin may change attendance at any time after the session started. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public SessionDetailDTO markAsAdmin(String sessionId, AttendanceRequest request) {
        Session session = lockSession(sessionId);
        mark(session, request, currentUserProvider.getCurrentUser());
        return detail(session, true, null);
    }

    /** GV-05: write what was taught; the session becomes DONE. */
    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public SessionDTO closeAsTeacher(String sessionId, CloseSessionRequest request) {
        Session session = lockSession(sessionId);
        requireSessionTeacher(session, currentUserProvider.getCurrentUser());
        return close(session, request.content());
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public SessionDTO closeAsAdmin(String sessionId, CloseSessionRequest request) {
        return close(lockSession(sessionId), request.content());
    }

    // ----- Admin changes (AD-06) -----

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public int generate(GenerateSessionsRequest request) {
        checkRange(request.from(), request.to());
        return sessionGenerator.generate(request.from(), request.to(), Texts.trimToNull(request.classId()));
    }

    /** Hủy buổi (holiday, teacher unavailable). */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public SessionDTO cancel(String sessionId, String reason) {
        Session session = lockSession(sessionId);
        requireUpcoming(session);
        SessionSnapshot before = SessionSnapshot.of(session);
        session.setStatus(SessionStatus.CANCELLED);
        session.setNote(Texts.trimToNull(reason));
        sessionRepository.save(session);
        auditService.record(AuditAction.CANCEL, AuditService.SESSIONS_TABLE, sessionId, before, SessionSnapshot.of(session));
        return SessionDTO.of(session);
    }

    /** Dời buổi: a new day and time (and maybe room); the teacher and room must be free then (BR-04). */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public SessionDTO reschedule(String sessionId, RescheduleRequest request) {
        Session session = lockSession(sessionId);
        requireUpcoming(session);
        Room room = Texts.trimToNull(request.roomId()) == null ? session.getRoom() : findRoom(request.roomId());
        requireFuture(request.date(), request.startTime());
        sessionRules.checkFree(sessionId, request.date(), request.startTime(), request.endTime(),
                session.getTeacher().getId(), room.getId());
        SessionSnapshot before = SessionSnapshot.of(session);
        session.setDate(request.date());
        session.setStartTime(request.startTime());
        session.setEndTime(request.endTime());
        session.setRoom(room);
        session.setNote(Texts.trimToNull(request.reason()));
        sessionRepository.save(session);
        auditService.record(AuditAction.UPDATE, AuditService.SESSIONS_TABLE, sessionId, before, SessionSnapshot.of(session));
        return SessionDTO.of(session);
    }

    /** Dạy thay: attendance rights and the taught-session count go to the substitute. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public SessionDTO substitute(String sessionId, String teacherId) {
        Session session = lockSession(sessionId);
        if (session.getStatus() != SessionStatus.SCHEDULED) {
            throw new AppException(ErrorCode.SESSION_STATUS_INVALID);
        }
        Teacher teacher = lockTeacher(teacherId);
        if (teacher.getStatus() != TeacherStatus.ACTIVE) {
            throw new AppException(ErrorCode.TEACHER_INACTIVE);
        }
        sessionRules.checkFree(sessionId, session.getDate(), session.getStartTime(), session.getEndTime(),
                teacher.getId(), session.getRoom().getId());
        SessionSnapshot before = SessionSnapshot.of(session);
        session.setTeacher(teacher);
        sessionRepository.save(session);
        auditService.record(AuditAction.UPDATE, AuditService.SESSIONS_TABLE, sessionId, before, SessionSnapshot.of(session));
        return SessionDTO.of(session);
    }

    /** A MAKEUP session for a class: for everyone, or only for students assigned to it later (AD-09). */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public SessionDTO createMakeupSession(String classId, MakeupSessionRequest request) {
        Clazz clazz = rowLocks.lock(Clazz.class, classId).orElseThrow(() -> new AppException(ErrorCode.CLASS_NOT_FOUND));
        if (clazz.isClosed()) {
            throw new AppException(ErrorCode.CLASS_CLOSED);
        }
        Room room = Texts.trimToNull(request.roomId()) == null ? clazz.getRoom() : findRoom(request.roomId());
        Teacher teacher = Texts.trimToNull(request.teacherId()) == null ? clazz.getTeacher()
                : lockTeacher(request.teacherId());
        if (teacher.getStatus() != TeacherStatus.ACTIVE) {
            throw new AppException(ErrorCode.TEACHER_INACTIVE);
        }
        requireFuture(request.date(), request.startTime());
        sessionRules.checkFree(null, request.date(), request.startTime(), request.endTime(), teacher.getId(), room.getId());
        Session session = sessionRepository.save(Session.builder()
                .clazz(clazz)
                .date(request.date())
                .startTime(request.startTime())
                .endTime(request.endTime())
                .room(room)
                .teacher(teacher)
                .type(SessionType.MAKEUP)
                .status(SessionStatus.SCHEDULED)
                .wholeClass(request.wholeClass())
                .build());
        auditService.record(AuditAction.CREATE, AuditService.SESSIONS_TABLE, session.getId(), null,
                SessionSnapshot.of(session));
        return SessionDTO.of(session);
    }

    // ----- helpers -----

    private void mark(Session session, AttendanceRequest request, User actor) {
        if (session.getStatus() == SessionStatus.CANCELLED) {
            throw new AppException(ErrorCode.SESSION_STATUS_INVALID);
        }
        if (!hasStarted(session)) {
            throw new AppException(ErrorCode.SESSION_NOT_STARTED);
        }
        Map<String, Rosters.Entry> roster = rosters.of(session).stream()
                .collect(Collectors.toMap(e -> e.student().getId(), Function.identity()));
        for (AttendanceRequest.Item item : request.items()) {
            Rosters.Entry entry = roster.get(item.studentId());
            if (entry == null) {
                throw new AppException(ErrorCode.STUDENT_NOT_IN_SESSION);
            }
            String note = Texts.trimToNull(item.note());
            Attendance attendance = entry.attendance();
            AttendanceStatus previous = attendance == null ? null : attendance.getStatus();
            if (attendance == null) {
                attendance = attendanceRepository.save(Attendance.builder()
                        .session(session)
                        .student(entry.student())
                        .status(item.status())
                        .note(note)
                        .markedBy(actor.getId())
                        .markedAt(clock.instant())
                        .build());
                auditService.record(AuditAction.CREATE, AuditService.ATTENDANCES_TABLE, attendance.getId(), null,
                        AttendanceSnapshot.of(attendance));
            } else if (attendance.getStatus() != item.status() || !Objects.equals(attendance.getNote(), note)) {
                AttendanceSnapshot before = AttendanceSnapshot.of(attendance);
                attendance.setStatus(item.status());
                attendance.setNote(note);
                attendance.setMarkedBy(actor.getId());
                attendance.setMarkedAt(clock.instant());
                attendanceRepository.save(attendance);
                auditService.record(AuditAction.UPDATE, AuditService.ATTENDANCES_TABLE, attendance.getId(), before,
                        AttendanceSnapshot.of(attendance));
            }
            // BR-08: an unreported absence alerts every family account of the student at once.
            if (item.status() == AttendanceStatus.ABSENT_UNNOTIFIED && previous != AttendanceStatus.ABSENT_UNNOTIFIED) {
                Student student = entry.student();
                notificationService.notifyFamilies(student.getId(), NotificationType.ABSENCE_ALERT,
                        "Vắng không báo: " + student.getFullName(),
                        "%s vắng buổi học lớp \"%s\" ngày %s lúc %s mà không báo trước."
                                .formatted(student.getFullName(), session.getClazz().getName(),
                                        Schedules.formatDate(session.getDate()), session.getStartTime()),
                        session.getId());
            }
        }
    }

    private SessionDTO close(Session session, String content) {
        if (session.getStatus() != SessionStatus.SCHEDULED) {
            throw new AppException(ErrorCode.SESSION_STATUS_INVALID);
        }
        if (!hasStarted(session)) {
            throw new AppException(ErrorCode.SESSION_NOT_STARTED);
        }
        SessionSnapshot before = SessionSnapshot.of(session);
        session.setContent(content.trim());
        session.setStatus(SessionStatus.DONE);
        sessionRepository.save(session);
        auditService.record(AuditAction.UPDATE, AuditService.SESSIONS_TABLE, session.getId(), before,
                SessionSnapshot.of(session));
        return SessionDTO.of(session);
    }

    SessionDetailDTO detail(Session session, boolean canMark, Instant editableUntil) {
        List<RosterEntryDTO> roster = rosters.of(session).stream().map(e -> {
            Attendance a = e.attendance();
            AbsenceNotice n = e.notice();
            AttendanceStatus status = a != null ? a.getStatus() : n != null ? AttendanceStatus.ABSENT_NOTIFIED : null;
            return new RosterEntryDTO(e.student().getId(), e.student().getCode(), e.student().getFullName(), e.guest(),
                    status, a == null && n != null, a == null ? null : a.getNote(), n == null ? null : n.getReason(),
                    a == null ? null : a.getMarkedAt());
        }).toList();
        return new SessionDetailDTO(SessionDTO.of(session), roster, canMark, editableUntil,
                session.getRoom().getCapacity());
    }

    private Instant editableUntil(Session session) {
        return session.endsAt(clock.getZone()).plus(settingsService.attendanceEditWindow());
    }

    private boolean hasStarted(Session session) {
        return !clock.instant().isBefore(session.startsAt(clock.getZone()));
    }

    private static void requireSessionTeacher(Session session, User user) {
        if (!session.getTeacher().getUser().getId().equals(user.getId())) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
    }

    private void requireUpcoming(Session session) {
        if (session.getStatus() != SessionStatus.SCHEDULED || hasStarted(session)) {
            throw new AppException(ErrorCode.SESSION_STATUS_INVALID);
        }
    }

    private void requireFuture(LocalDate date, java.time.LocalTime start) {
        if (!java.time.LocalDateTime.of(date, start).atZone(clock.getZone()).toInstant().isAfter(clock.instant())) {
            throw new AppException(ErrorCode.TIME_IN_PAST);
        }
    }

    private static void checkRange(LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > MAX_RANGE_DAYS) {
            throw new AppException(ErrorCode.DATE_RANGE_INVALID);
        }
    }

    /** For changes: two people changing one session (cancel, move, substitute, close, mark) take turns. */
    private Session lockSession(String id) {
        return rowLocks.lock(Session.class, id).orElseThrow(() -> new AppException(ErrorCode.SESSION_NOT_FOUND));
    }

    Session findSession(String id) {
        return sessionRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.SESSION_NOT_FOUND));
    }

    private Teacher lockTeacher(String id) {
        return rowLocks.lock(Teacher.class, id).orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
    }

    private Room findRoom(String id) {
        return roomRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.ROOM_NOT_FOUND));
    }
}
