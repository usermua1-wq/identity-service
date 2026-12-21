package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.response.*;
import com.devteria.identity_service.entity.*;
import com.devteria.identity_service.enums.HomeworkStatus;
import com.devteria.identity_service.enums.SessionStatus;
import com.devteria.identity_service.repository.*;
import com.devteria.identity_service.security.DataScopeService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * PH-07: a family's view of a child's learning: session log, comments, homework, published scores (BR-09).
 * A student who left a class keeps its history.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class FamilyLearningService {
    DataScopeService dataScopeService;
    CommentService commentService;
    CommentRepository commentRepository;
    EnrollmentRepository enrollmentRepository;
    HomeworkRepository homeworkRepository;
    HomeworkResultRepository resultRepository;
    TestScoreRepository scoreRepository;
    AttendanceRepository attendanceRepository;
    FamilyPortalService familyPortalService;
    Clock clock;

    @PreAuthorize("hasRole('FAMILY')")
    @Transactional(readOnly = true)
    public List<CommentDTO> comments(String studentId) {
        dataScopeService.checkStudentAccess(studentId);
        return commentService.forStudent(studentId);
    }

    /** Homework given while the student was in the class (or already marked for them), newest due date first. */
    @PreAuthorize("hasRole('FAMILY')")
    @Transactional(readOnly = true)
    public List<StudentHomeworkDTO> homework(String studentId) {
        dataScopeService.checkStudentAccess(studentId);
        List<Enrollment> enrollments = enrollmentRepository.findAllByStudentId(studentId);
        Set<String> classIds = enrollments.stream().map(e -> e.getClazz().getId()).collect(Collectors.toSet());
        if (classIds.isEmpty()) {
            return List.of();
        }
        List<Homework> all = homeworkRepository.findByClasses(classIds);
        Map<String, HomeworkResult> results = all.isEmpty() ? Map.of()
                : resultRepository.findForStudent(studentId, all.stream().map(Homework::getId).toList()).stream()
                .collect(Collectors.toMap(r -> r.getHomework().getId(), Function.identity()));
        LocalDate today = LocalDate.now(clock);
        return all.stream()
                .filter(h -> results.containsKey(h.getId()) || enrollments.stream().anyMatch(e ->
                        e.getClazz().getId().equals(h.getClazz().getId()) && Rosters.inClassOn(e, h.getAssignedOn())))
                .map(h -> {
                    HomeworkResult r = results.get(h.getId());
                    boolean done = r != null && r.getStatus() != HomeworkStatus.NOT_DONE;
                    return new StudentHomeworkDTO(HomeworkDTO.of(h, 0), r == null ? null : r.getStatus(),
                            r == null ? null : r.getScore(), r == null ? null : r.getComment(),
                            !done && today.isAfter(h.getDueDate()));
                })
                .toList();
    }

    /** BR-09: published scores only, oldest first, which is the order of the progress chart. */
    @PreAuthorize("hasRole('FAMILY')")
    @Transactional(readOnly = true)
    public List<StudentScoreDTO> scores(String studentId) {
        dataScopeService.checkStudentAccess(studentId);
        return scoreRepository.findPublishedForStudent(studentId).stream().map(StudentScoreDTO::of).toList();
    }

    /** The month's sessions that took place (not cancelled, already started), with the teacher's comment. */
    @PreAuthorize("hasRole('FAMILY')")
    @Transactional(readOnly = true)
    public List<JournalEntryDTO> journal(String studentId, YearMonth month) {
        List<StudentSessionDTO> sessions = familyPortalService.getStudentSessions(studentId, month.atDay(1),
                month.atEndOfMonth());
        Map<String, String> comments = new HashMap<>();
        for (Comment c : commentRepository.findByStudent(studentId)) {
            if (c.getSession() != null) {
                comments.put(c.getSession().getId(), c.getContent());
            }
        }
        java.time.LocalDateTime now = java.time.LocalDateTime.now(clock);
        return sessions.stream()
                .filter(s -> s.session().status() != SessionStatus.CANCELLED)
                .filter(s -> !s.session().date().atTime(s.session().startTime()).isAfter(now))
                .sorted(Comparator.comparing((StudentSessionDTO s) -> s.session().date())
                        .thenComparing(s -> s.session().startTime()).reversed())
                .map(s -> new JournalEntryDTO(s.session(), s.attendance(), comments.get(s.session().id())))
                .toList();
    }
}
