package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppLearningProperties;
import com.devteria.identity_service.dto.request.ScoresRequest;
import com.devteria.identity_service.dto.request.TestRequest;
import com.devteria.identity_service.dto.response.TestDTO;
import com.devteria.identity_service.dto.response.TestDetailDTO;
import com.devteria.identity_service.entity.*;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.enums.NotificationType;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.ClassTestRepository;
import com.devteria.identity_service.repository.TestScoreRepository;
import com.devteria.identity_service.service.AuditSnapshots.ClassTestSnapshot;
import com.devteria.identity_service.service.AuditSnapshots.TestScoreSnapshot;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * GV-08: tests and scores. Scores are drafts only the teacher (and the Admin) sees until the test is published
 * (BR-09). Changing a published score is audited and the family is told; a published score below
 * app.learning.low-score-percent of the max alerts the family (PH-11).
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ClassTestService {
    ClassTestRepository testRepository;
    TestScoreRepository scoreRepository;
    LearningAccess learningAccess;
    AuditService auditService;
    NotificationService notificationService;
    AppLearningProperties properties;
    SettingsService settingsService;
    Clock clock;

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    @Transactional(readOnly = true)
    public List<TestDTO> list(String classId) {
        learningAccess.readableClass(classId);
        List<ClassTest> tests = testRepository.findByClass(classId);
        Map<String, Long> scored = counts(tests.stream().map(ClassTest::getId).toList());
        return tests.stream().map(t -> TestDTO.of(t, scored.getOrDefault(t.getId(), 0L))).toList();
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    @Transactional(readOnly = true)
    public TestDetailDTO get(String testId) {
        ClassTest test = find(testId);
        Clazz clazz = learningAccess.readableClass(test.getClazz().getId());
        Map<String, TestScore> scores = scoresOf(testId);
        List<Student> students = LearningAccess.withExisting(learningAccess.studentsOn(clazz.getId(), test.getDate()),
                scores.values().stream().map(TestScore::getStudent).toList());
        List<TestDetailDTO.Row> rows = students.stream().map(s -> {
            TestScore score = scores.get(s.getId());
            return new TestDetailDTO.Row(s.getId(), s.getCode(), s.getFullName(), score == null ? null : score.getScore());
        }).toList();
        return new TestDetailDTO(TestDTO.of(test, scores.size()), learningAccess.isOwnClass(clazz), rows);
    }

    /** Admin (read only): a student's scores in every class, drafts marked as such. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<com.devteria.identity_service.dto.response.StudentScoreDTO> scoresForStudent(String studentId) {
        return scoreRepository.findAllForStudent(studentId).stream()
                .map(com.devteria.identity_service.dto.response.StudentScoreDTO::of).toList();
    }

    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public TestDTO create(String classId, TestRequest request) {
        Clazz clazz = learningAccess.ownClass(classId);
        ClassTest test = ClassTest.builder()
                .clazz(clazz)
                .name(request.name().trim())
                .date(request.date())
                .maxScore(LearningAccess.checkMaxScore(request.maxScore() != null ? request.maxScore()
                        : BigDecimal.valueOf(properties.defaultMaxScore())))
                .teacher(learningAccess.currentTeacher())
                .createdAt(clock.instant())
                .build();
        testRepository.save(test);
        auditService.record(AuditAction.CREATE, AuditService.CLASS_TESTS_TABLE, test.getId(), null,
                ClassTestSnapshot.of(test));
        return TestDTO.of(test, 0);
    }

    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public TestDTO update(String testId, TestRequest request) {
        ClassTest test = find(testId);
        learningAccess.ownClass(test.getClazz().getId());
        Map<String, TestScore> scores = scoresOf(testId);
        BigDecimal max = request.maxScore() != null ? LearningAccess.checkMaxScore(request.maxScore()) : test.getMaxScore();
        if (scores.values().stream().anyMatch(s -> s.getScore().compareTo(max) > 0)) {
            throw new AppException(ErrorCode.MAX_SCORE_TOO_LOW);
        }
        ClassTestSnapshot before = ClassTestSnapshot.of(test);
        test.setName(request.name().trim());
        test.setDate(request.date());
        test.setMaxScore(max);
        testRepository.save(test);
        auditService.record(AuditAction.UPDATE, AuditService.CLASS_TESTS_TABLE, testId, before, ClassTestSnapshot.of(test));
        return TestDTO.of(test, scores.size());
    }

    /** Only drafts: once families have seen scores, the test stays. */
    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public void delete(String testId) {
        ClassTest test = find(testId);
        learningAccess.ownClass(test.getClazz().getId());
        if (test.isPublished()) {
            throw new AppException(ErrorCode.TEST_PUBLISHED);
        }
        for (TestScore score : scoresOf(testId).values()) {
            auditService.record(AuditAction.DELETE, AuditService.TEST_SCORES_TABLE, score.getId(),
                    TestScoreSnapshot.of(score), null);
            scoreRepository.delete(score);
        }
        ClassTestSnapshot before = ClassTestSnapshot.of(test);
        testRepository.delete(test);
        auditService.record(AuditAction.DELETE, AuditService.CLASS_TESTS_TABLE, testId, before, null);
    }

    /** Enter the whole class at once; a null score removes it. Works the same before and after publishing. */
    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public TestDetailDTO saveScores(String testId, ScoresRequest request) {
        ClassTest test = find(testId);
        learningAccess.ownClass(test.getClazz().getId());
        Map<String, TestScore> scores = scoresOf(testId);
        Map<String, Student> roster = new HashMap<>();
        learningAccess.studentsOn(test.getClazz().getId(), test.getDate()).forEach(s -> roster.put(s.getId(), s));
        for (ScoresRequest.Item item : request.items()) {
            BigDecimal value = item.score() == null ? null : LearningAccess.checkScore(item.score(), test.getMaxScore());
            TestScore score = scores.get(item.studentId());
            if (score == null) {
                Student student = roster.get(item.studentId());
                if (student == null) {
                    throw new AppException(ErrorCode.STUDENT_NOT_IN_CLASS);
                }
                if (value == null) {
                    continue;
                }
                score = scoreRepository.save(TestScore.builder().test(test).student(student).score(value)
                        .updatedAt(clock.instant()).build());
                auditService.record(AuditAction.CREATE, AuditService.TEST_SCORES_TABLE, score.getId(), null,
                        TestScoreSnapshot.of(score));
                if (test.isPublished()) {
                    tellChanged(test, student, null, value);
                }
            } else if (value == null) {
                auditService.record(AuditAction.DELETE, AuditService.TEST_SCORES_TABLE, score.getId(),
                        TestScoreSnapshot.of(score), null);
                scoreRepository.delete(score);
                if (test.isPublished()) {
                    tellChanged(test, score.getStudent(), score.getScore(), null);
                }
            } else if (score.getScore().compareTo(value) != 0) {
                TestScoreSnapshot before = TestScoreSnapshot.of(score);
                BigDecimal old = score.getScore();
                score.setScore(value);
                score.setUpdatedAt(clock.instant());
                scoreRepository.save(score);
                auditService.record(AuditAction.UPDATE, AuditService.TEST_SCORES_TABLE, score.getId(), before,
                        TestScoreSnapshot.of(score));
                if (test.isPublished()) {
                    tellChanged(test, score.getStudent(), old, value);
                }
            }
        }
        return get(testId);
    }

    /** Families see the scores from now on; each scored student's family is told (or alerted for a low score). */
    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public TestDetailDTO publish(String testId) {
        ClassTest test = find(testId);
        learningAccess.ownClass(test.getClazz().getId());
        if (!test.isPublished()) {
            ClassTestSnapshot before = ClassTestSnapshot.of(test);
            test.setPublished(true);
            test.setPublishedAt(clock.instant());
            testRepository.save(test);
            auditService.record(AuditAction.PUBLISH, AuditService.CLASS_TESTS_TABLE, testId, before,
                    ClassTestSnapshot.of(test));
            for (TestScore score : scoresOf(testId).values()) {
                boolean low = isLow(score.getScore(), test.getMaxScore());
                notificationService.notifyFamilies(score.getStudent().getId(),
                        low ? NotificationType.LOW_SCORE : NotificationType.TEST_PUBLISHED,
                        (low ? "Điểm thấp: " : "Có điểm kiểm tra: ") + score.getStudent().getFullName(),
                        describe(test) + ": " + LearningAccess.scoreText(score.getScore(), test.getMaxScore()) + ".", null);
            }
        }
        return get(testId);
    }

    boolean isLow(BigDecimal score, BigDecimal max) {
        return score.multiply(BigDecimal.valueOf(100))
                .compareTo(max.multiply(BigDecimal.valueOf(settingsService.get(com.devteria.identity_service.enums.SettingKey.LOW_SCORE_PERCENT)))) < 0;
    }

    private void tellChanged(ClassTest test, Student student, BigDecimal old, BigDecimal value) {
        String before = old == null ? "chưa có" : LearningAccess.scoreText(old, test.getMaxScore());
        String after = value == null ? "đã xóa" : LearningAccess.scoreText(value, test.getMaxScore());
        notificationService.notifyFamilies(student.getId(), NotificationType.SCORE_CHANGED,
                "Điểm đã được sửa: " + student.getFullName(),
                describe(test) + ": " + before + " → " + after + ".", null);
        if (value != null && isLow(value, test.getMaxScore()) && (old == null || !isLow(old, test.getMaxScore()))) {
            notificationService.notifyFamilies(student.getId(), NotificationType.LOW_SCORE,
                    "Điểm thấp: " + student.getFullName(),
                    describe(test) + ": " + LearningAccess.scoreText(value, test.getMaxScore()) + ".", null);
        }
    }

    private static String describe(ClassTest test) {
        return "Lớp " + test.getClazz().getName() + ", bài \"" + test.getName() + "\" ngày "
                + test.getDate().format(HomeworkService.DAY);
    }

    private Map<String, TestScore> scoresOf(String testId) {
        return scoreRepository.findByTestId(testId).stream()
                .collect(Collectors.toMap(s -> s.getStudent().getId(), Function.identity()));
    }

    private Map<String, Long> counts(List<String> testIds) {
        if (testIds.isEmpty()) {
            return Map.of();
        }
        return scoreRepository.countByTest(testIds).stream()
                .collect(Collectors.toMap(row -> (String) row[0], row -> (Long) row[1]));
    }

    private ClassTest find(String testId) {
        return testRepository.findById(testId).orElseThrow(() -> new AppException(ErrorCode.TEST_NOT_FOUND));
    }
}
