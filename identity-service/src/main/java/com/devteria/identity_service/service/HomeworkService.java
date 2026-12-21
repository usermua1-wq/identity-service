package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.request.HomeworkMarkRequest;
import com.devteria.identity_service.dto.request.HomeworkRequest;
import com.devteria.identity_service.dto.response.HomeworkDTO;
import com.devteria.identity_service.dto.response.HomeworkDetailDTO;
import com.devteria.identity_service.entity.*;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.enums.HomeworkStatus;
import com.devteria.identity_service.enums.NotificationType;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.HomeworkRepository;
import com.devteria.identity_service.repository.HomeworkResultRepository;
import com.devteria.identity_service.repository.SessionRepository;
import com.devteria.identity_service.service.AuditSnapshots.HomeworkResultSnapshot;
import com.devteria.identity_service.service.AuditSnapshots.HomeworkSnapshot;
import com.devteria.identity_service.util.Texts;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** GV-07: homework of a class, written and marked by the class's teacher; the Admin only reads. */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class HomeworkService {
    static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    HomeworkRepository homeworkRepository;
    HomeworkResultRepository resultRepository;
    SessionRepository sessionRepository;
    LearningAccess learningAccess;
    AuditService auditService;
    NotificationService notificationService;
    Clock clock;

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    @Transactional(readOnly = true)
    public List<HomeworkDTO> list(String classId) {
        learningAccess.readableClass(classId);
        List<Homework> homework = homeworkRepository.findByClass(classId);
        Map<String, Long> marked = counts(homework.stream().map(Homework::getId).toList());
        return homework.stream().map(h -> HomeworkDTO.of(h, marked.getOrDefault(h.getId(), 0L))).toList();
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    @Transactional(readOnly = true)
    public HomeworkDetailDTO get(String homeworkId) {
        Homework homework = find(homeworkId);
        Clazz clazz = learningAccess.readableClass(homework.getClazz().getId());
        Map<String, HomeworkResult> results = resultRepository.findByHomeworkId(homeworkId).stream()
                .collect(Collectors.toMap(r -> r.getStudent().getId(), Function.identity()));
        List<Student> students = LearningAccess.withExisting(
                learningAccess.studentsOn(clazz.getId(), homework.getAssignedOn()),
                results.values().stream().map(HomeworkResult::getStudent).toList());
        List<HomeworkDetailDTO.Row> rows = students.stream().map(s -> {
            HomeworkResult r = results.get(s.getId());
            return new HomeworkDetailDTO.Row(s.getId(), s.getCode(), s.getFullName(), r == null ? null : r.getStatus(),
                    r == null ? null : r.getScore(), r == null ? null : r.getComment());
        }).toList();
        return new HomeworkDetailDTO(HomeworkDTO.of(homework, results.size()), learningAccess.isOwnClass(clazz), rows);
    }

    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public HomeworkDTO create(String classId, HomeworkRequest request) {
        Clazz clazz = learningAccess.ownClass(classId);
        LocalDate today = LocalDate.now(clock);
        Homework homework = Homework.builder()
                .clazz(clazz)
                .teacher(learningAccess.currentTeacher())
                .assignedOn(today)
                .createdAt(clock.instant())
                .build();
        apply(homework, request);
        homeworkRepository.save(homework);
        auditService.record(AuditAction.CREATE, AuditService.HOMEWORK_TABLE, homework.getId(), null,
                HomeworkSnapshot.of(homework));
        return HomeworkDTO.of(homework, 0);
    }

    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public HomeworkDTO update(String homeworkId, HomeworkRequest request) {
        Homework homework = find(homeworkId);
        learningAccess.ownClass(homework.getClazz().getId());
        HomeworkSnapshot before = HomeworkSnapshot.of(homework);
        apply(homework, request);
        homeworkRepository.save(homework);
        auditService.record(AuditAction.UPDATE, AuditService.HOMEWORK_TABLE, homeworkId, before,
                HomeworkSnapshot.of(homework));
        return HomeworkDTO.of(homework, counts(List.of(homeworkId)).getOrDefault(homeworkId, 0L));
    }

    /** Only while nobody is marked, so no family loses a record. */
    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public void delete(String homeworkId) {
        Homework homework = find(homeworkId);
        learningAccess.ownClass(homework.getClazz().getId());
        if (resultRepository.existsByHomeworkId(homeworkId)) {
            throw new AppException(ErrorCode.HOMEWORK_HAS_RESULTS);
        }
        HomeworkSnapshot before = HomeworkSnapshot.of(homework);
        homeworkRepository.delete(homework);
        auditService.record(AuditAction.DELETE, AuditService.HOMEWORK_TABLE, homeworkId, before, null);
    }

    /**
     * Marks done / not done / late, with an optional score out of 10 and a comment. PH-11: a student marked NOT_DONE
     * on or after the due date gets one alert to the family per homework.
     */
    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public HomeworkDetailDTO mark(String homeworkId, HomeworkMarkRequest request) {
        Homework homework = find(homeworkId);
        learningAccess.ownClass(homework.getClazz().getId());
        Map<String, HomeworkResult> results = resultRepository.findByHomeworkId(homeworkId).stream()
                .collect(Collectors.toMap(r -> r.getStudent().getId(), Function.identity()));
        Map<String, Student> roster = new HashMap<>();
        learningAccess.studentsOn(homework.getClazz().getId(), homework.getAssignedOn())
                .forEach(s -> roster.put(s.getId(), s));
        LocalDate today = LocalDate.now(clock);
        for (HomeworkMarkRequest.Item item : request.items()) {
            BigDecimal score = item.score() == null ? null : LearningAccess.checkScore(item.score(), LearningAccess.HOMEWORK_MAX);
            String comment = Texts.trimToNull(item.comment());
            HomeworkResult result = results.get(item.studentId());
            if (result == null) {
                Student student = roster.get(item.studentId());
                if (student == null) {
                    throw new AppException(ErrorCode.STUDENT_NOT_IN_CLASS);
                }
                result = HomeworkResult.builder().homework(homework).student(student).status(item.status())
                        .score(score).comment(comment).markedAt(clock.instant()).build();
                resultRepository.save(result);
                auditService.record(AuditAction.CREATE, AuditService.HOMEWORK_RESULTS_TABLE, result.getId(), null,
                        HomeworkResultSnapshot.of(result));
            } else if (result.getStatus() != item.status() || !Objects.equals(result.getScore(), score)
                    || !Objects.equals(result.getComment(), comment)) {
                HomeworkResultSnapshot before = HomeworkResultSnapshot.of(result);
                result.setStatus(item.status());
                result.setScore(score);
                result.setComment(comment);
                result.setMarkedAt(clock.instant());
                resultRepository.save(result);
                auditService.record(AuditAction.UPDATE, AuditService.HOMEWORK_RESULTS_TABLE, result.getId(), before,
                        HomeworkResultSnapshot.of(result));
            }
            if (result.getStatus() == HomeworkStatus.NOT_DONE && !today.isBefore(homework.getDueDate())
                    && result.getAlertedAt() == null) {
                notificationService.notifyFamilies(result.getStudent().getId(), NotificationType.HOMEWORK_MISSED,
                        "Chưa làm bài tập: " + result.getStudent().getFullName(),
                        "Lớp " + homework.getClazz().getName() + ": bài \"" + homework.getTitle() + "\" (hạn "
                                + homework.getDueDate().format(DAY) + ") chưa làm.", null);
                result.setAlertedAt(clock.instant());
                resultRepository.save(result);
            }
        }
        return get(homeworkId);
    }

    private void apply(Homework homework, HomeworkRequest request) {
        if (request.dueDate().isBefore(homework.getAssignedOn())) {
            throw new AppException(ErrorCode.DATE_RANGE_INVALID);
        }
        homework.setTitle(request.title().trim());
        homework.setDescription(Texts.trimToNull(request.description()));
        homework.setAttachment(Texts.trimToNull(request.attachment()));
        homework.setDueDate(request.dueDate());
        String sessionId = Texts.trimToNull(request.sessionId());
        if (sessionId == null) {
            homework.setSession(null);
        } else {
            Session session = sessionRepository.findById(sessionId)
                    .filter(s -> s.getClazz().getId().equals(homework.getClazz().getId()))
                    .orElseThrow(() -> new AppException(ErrorCode.SESSION_NOT_FOUND));
            homework.setSession(session);
        }
    }

    private Map<String, Long> counts(List<String> homeworkIds) {
        if (homeworkIds.isEmpty()) {
            return Map.of();
        }
        return resultRepository.countByHomework(homeworkIds).stream()
                .collect(Collectors.toMap(row -> (String) row[0], row -> (Long) row[1]));
    }

    private Homework find(String homeworkId) {
        return homeworkRepository.findById(homeworkId).orElseThrow(() -> new AppException(ErrorCode.HOMEWORK_NOT_FOUND));
    }
}
