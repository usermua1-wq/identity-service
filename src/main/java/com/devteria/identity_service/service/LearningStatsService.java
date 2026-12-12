package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppLearningProperties;
import com.devteria.identity_service.dto.response.ClassStatsDTO;
import com.devteria.identity_service.dto.response.TestDTO;
import com.devteria.identity_service.entity.*;
import com.devteria.identity_service.enums.AttendanceStatus;
import com.devteria.identity_service.enums.SessionStatus;
import com.devteria.identity_service.repository.AttendanceRepository;
import com.devteria.identity_service.repository.ClassTestRepository;
import com.devteria.identity_service.repository.SessionRepository;
import com.devteria.identity_service.repository.TestScoreRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

/** GV-11: a teacher's own figures: score progress per student, who is absent often, sessions taught. */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('TEACHER')")
public class LearningStatsService {
    static final Set<AttendanceStatus> ABSENT = EnumSet.of(AttendanceStatus.ABSENT_NOTIFIED,
            AttendanceStatus.ABSENT_UNNOTIFIED);

    ClassTestRepository testRepository;
    TestScoreRepository scoreRepository;
    AttendanceRepository attendanceRepository;
    SessionRepository sessionRepository;
    LearningAccess learningAccess;
    AppLearningProperties properties;

    /** Scores cover every test of the class (drafts too, the teacher's own data); absences cover the month. */
    @Transactional(readOnly = true)
    public ClassStatsDTO classStats(String classId, YearMonth month) {
        Clazz clazz = learningAccess.ownClass(classId);
        Teacher me = learningAccess.currentTeacher();
        List<ClassTest> tests = testRepository.findByClass(classId).stream()
                .sorted(Comparator.comparing(ClassTest::getDate).thenComparing(ClassTest::getCreatedAt))
                .toList();
        List<TestScore> scores = tests.isEmpty() ? List.of()
                : scoreRepository.findByTestIds(tests.stream().map(ClassTest::getId).toList());
        Map<String, Map<String, BigDecimal>> byStudent = new HashMap<>();
        Map<String, Student> scored = new HashMap<>();
        for (TestScore s : scores) {
            byStudent.computeIfAbsent(s.getStudent().getId(), k -> new HashMap<>()).put(s.getTest().getId(), s.getScore());
            scored.put(s.getStudent().getId(), s.getStudent());
        }
        Map<String, Long> absences = attendanceRepository.findForReport(month.atDay(1), month.atEndOfMonth(), classId)
                .stream()
                .filter(a -> ABSENT.contains(a.getStatus()))
                .collect(Collectors.groupingBy(a -> a.getStudent().getId(), Collectors.counting()));
        List<Student> students = LearningAccess.withExisting(
                learningAccess.studentsDuring(classId, month.atDay(1), month.atEndOfMonth()), scored.values());
        int threshold = properties.frequentAbsences();
        List<ClassStatsDTO.Row> rows = students.stream().map(s -> {
            Map<String, BigDecimal> mine = byStudent.getOrDefault(s.getId(), Map.of());
            int absent = absences.getOrDefault(s.getId(), 0L).intValue();
            return new ClassStatsDTO.Row(s.getId(), s.getCode(), s.getFullName(),
                    tests.stream().map(t -> mine.get(t.getId())).toList(), absent, absent >= threshold);
        }).toList();
        Map<String, Long> counts = scores.stream().collect(Collectors.groupingBy(s -> s.getTest().getId(), Collectors.counting()));
        long taught = sessionRepository.countByTeacherIdAndStatusAndDateBetween(me.getId(), SessionStatus.DONE,
                month.atDay(1), month.atEndOfMonth());
        return new ClassStatsDTO(classId, clazz.getName(), month.toString(), taught, threshold,
                tests.stream().map(t -> TestDTO.of(t, counts.getOrDefault(t.getId(), 0L))).toList(), rows);
    }
}
