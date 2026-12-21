package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppLearningProperties;
import com.devteria.identity_service.dto.request.CommentsRequest;
import com.devteria.identity_service.dto.response.CommentDTO;
import com.devteria.identity_service.dto.response.CommentSheetDTO;
import com.devteria.identity_service.dto.response.StudentCommentRowDTO;
import com.devteria.identity_service.dto.response.TeacherBriefDTO;
import com.devteria.identity_service.entity.*;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.enums.CommentType;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.SessionStatus;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.CommentRepository;
import com.devteria.identity_service.repository.SessionRepository;
import com.devteria.identity_service.security.CurrentUserProvider;
import com.devteria.identity_service.security.DataScopeService;
import com.devteria.identity_service.service.AuditSnapshots.CommentSnapshot;
import com.devteria.identity_service.util.Texts;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * GV-06: quick comments after a session (by whoever taught it, a substitute included) and monthly comments (by the
 * class's teacher). The Admin reads them; families read their own children's in FamilyLearningService.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CommentService {
    CommentRepository commentRepository;
    SessionRepository sessionRepository;
    Rosters rosters;
    LearningAccess learningAccess;
    CurrentUserProvider currentUserProvider;
    DataScopeService dataScopeService;
    AuditService auditService;
    AppLearningProperties properties;
    Clock clock;

    // ----- Session comments -----

    /** The session's teacher, the class's teacher, or the Admin. */
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    @Transactional(readOnly = true)
    public CommentSheetDTO getSessionComments(String sessionId) {
        Session session = findSession(sessionId);
        User me = currentUserProvider.getCurrentUser();
        boolean teachesIt = teaches(session, me);
        if (me.getRole() == Role.TEACHER && !teachesIt
                && !session.getClazz().getTeacher().getUser().getId().equals(me.getId())) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        boolean canEdit = teachesIt && session.getStatus() != SessionStatus.CANCELLED && hasStarted(session);
        Map<String, Comment> comments = commentRepository.findBySessionId(sessionId).stream()
                .collect(Collectors.toMap(c -> c.getStudent().getId(), Function.identity()));
        List<Student> students = LearningAccess.withExisting(
                rosters.of(session).stream().map(Rosters.Entry::student).toList(),
                comments.values().stream().map(Comment::getStudent).toList());
        return new CommentSheetDTO(sessionId, session.getClazz().getId(), session.getClazz().getName(), null, canEdit,
                properties.commentTemplates(), rows(students, comments));
    }

    /** Only whoever teaches the session, once it has started (BR: a substitute writes for their session). */
    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public CommentSheetDTO saveSessionComments(String sessionId, CommentsRequest request) {
        Session session = findSession(sessionId);
        if (!teaches(session, currentUserProvider.getCurrentUser())) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        if (session.getStatus() == SessionStatus.CANCELLED) {
            throw new AppException(ErrorCode.SESSION_STATUS_INVALID);
        }
        if (!hasStarted(session)) {
            throw new AppException(ErrorCode.SESSION_NOT_STARTED);
        }
        Map<String, Student> roster = new HashMap<>();
        rosters.of(session).forEach(e -> roster.put(e.student().getId(), e.student()));
        Teacher me = learningAccess.currentTeacher();
        for (CommentsRequest.Item item : request.items()) {
            Optional<Comment> existing = commentRepository.findBySessionIdAndStudentId(sessionId, item.studentId());
            Student student = roster.get(item.studentId());
            if (student == null && existing.isEmpty()) {
                throw new AppException(ErrorCode.STUDENT_NOT_IN_SESSION);
            }
            save(existing, item.content(), me, () -> Comment.builder()
                    .clazz(session.getClazz())
                    .session(session)
                    .student(student)
                    .type(CommentType.SESSION));
        }
        return getSessionComments(sessionId);
    }

    // ----- Monthly comments -----

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    @Transactional(readOnly = true)
    public CommentSheetDTO getMonthly(String classId, YearMonth month) {
        Clazz clazz = learningAccess.readableClass(classId);
        String period = month.toString();
        Map<String, Comment> comments = commentRepository.findMonthly(classId, period).stream()
                .collect(Collectors.toMap(c -> c.getStudent().getId(), Function.identity()));
        List<Student> students = LearningAccess.withExisting(
                learningAccess.studentsDuring(classId, month.atDay(1), month.atEndOfMonth()),
                comments.values().stream().map(Comment::getStudent).toList());
        return new CommentSheetDTO(null, classId, clazz.getName(), period, learningAccess.isOwnClass(clazz),
                properties.commentTemplates(), rows(students, comments));
    }

    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public CommentSheetDTO saveMonthly(String classId, YearMonth month, CommentsRequest request) {
        Clazz clazz = learningAccess.ownClass(classId);
        String period = month.toString();
        Map<String, Student> students = new HashMap<>();
        learningAccess.studentsDuring(classId, month.atDay(1), month.atEndOfMonth())
                .forEach(s -> students.put(s.getId(), s));
        Teacher me = learningAccess.currentTeacher();
        for (CommentsRequest.Item item : request.items()) {
            Optional<Comment> existing = commentRepository.findByClazzIdAndStudentIdAndPeriod(classId, item.studentId(), period);
            Student student = students.get(item.studentId());
            if (student == null && existing.isEmpty()) {
                throw new AppException(ErrorCode.STUDENT_NOT_IN_CLASS);
            }
            save(existing, item.content(), me, () -> Comment.builder()
                    .clazz(clazz)
                    .student(student)
                    .type(CommentType.MONTHLY)
                    .period(period));
        }
        return getMonthly(classId, month);
    }

    // ----- Reading by student -----

    /** Admin (read only): everything written about a student. Families use FamilyLearningService. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<CommentDTO> getForStudent(String studentId) {
        dataScopeService.checkStudentAccess(studentId);
        return forStudent(studentId);
    }

    /** Newest first: session comments by session date, monthly ones as of the end of their month. */
    List<CommentDTO> forStudent(String studentId) {
        return commentRepository.findByStudent(studentId).stream()
                .map(CommentDTO::of)
                .sorted(Comparator.comparing(CommentService::sortDate).reversed())
                .toList();
    }

    private static java.time.LocalDate sortDate(CommentDTO c) {
        return c.sessionDate() != null ? c.sessionDate() : YearMonth.parse(c.period()).atEndOfMonth();
    }

    // ----- helpers -----

    private void save(Optional<Comment> existing, String content, Teacher me,
                      java.util.function.Supplier<Comment.CommentBuilder> fresh) {
        String text = Texts.trimToNull(content);
        if (existing.isPresent()) {
            Comment comment = existing.get();
            CommentSnapshot before = CommentSnapshot.of(comment);
            if (text == null) {
                commentRepository.delete(comment);
                auditService.record(AuditAction.DELETE, AuditService.COMMENTS_TABLE, comment.getId(), before, null);
            } else if (!text.equals(comment.getContent())) {
                comment.setContent(text);
                comment.setTeacher(me);
                comment.setUpdatedAt(clock.instant());
                commentRepository.save(comment);
                auditService.record(AuditAction.UPDATE, AuditService.COMMENTS_TABLE, comment.getId(), before,
                        CommentSnapshot.of(comment));
            }
        } else if (text != null) {
            Comment comment = commentRepository.save(fresh.get()
                    .teacher(me)
                    .content(text)
                    .createdAt(clock.instant())
                    .build());
            auditService.record(AuditAction.CREATE, AuditService.COMMENTS_TABLE, comment.getId(), null,
                    CommentSnapshot.of(comment));
        }
    }

    private static List<StudentCommentRowDTO> rows(List<Student> students, Map<String, Comment> comments) {
        return students.stream().map(s -> {
            Comment c = comments.get(s.getId());
            return new StudentCommentRowDTO(s.getId(), s.getCode(), s.getFullName(), c == null ? null : c.getId(),
                    c == null ? null : c.getContent(), c == null ? null : TeacherBriefDTO.of(c.getTeacher()).fullName(),
                    c == null ? null : (c.getUpdatedAt() != null ? c.getUpdatedAt() : c.getCreatedAt()));
        }).toList();
    }

    private Session findSession(String sessionId) {
        return sessionRepository.findById(sessionId).orElseThrow(() -> new AppException(ErrorCode.SESSION_NOT_FOUND));
    }

    private static boolean teaches(Session session, User user) {
        return user.getRole() == Role.TEACHER && session.getTeacher().getUser().getId().equals(user.getId());
    }

    private boolean hasStarted(Session session) {
        return !clock.instant().isBefore(session.startsAt(clock.getZone()));
    }
}
