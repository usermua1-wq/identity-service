package com.devteria.identity_service.service;

import com.devteria.identity_service.entity.*;
import com.devteria.identity_service.enums.EnrollmentStatus;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.ClassRepository;
import com.devteria.identity_service.repository.EnrollmentRepository;
import com.devteria.identity_service.repository.TeacherRepository;
import com.devteria.identity_service.security.CurrentUserProvider;
import com.devteria.identity_service.security.DataScopeService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/**
 * Phase 5 access and roster rules shared by the comment, homework and test services (callers carry the role checks).
 * Writing is for the class's own teacher only; reading also for the Admin (data scope).
 */
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class LearningAccess {
    static final BigDecimal MAX_ALLOWED = BigDecimal.valueOf(1000);
    static final BigDecimal HOMEWORK_MAX = BigDecimal.TEN;

    ClassRepository classRepository;
    TeacherRepository teacherRepository;
    EnrollmentRepository enrollmentRepository;
    CurrentUserProvider currentUserProvider;
    DataScopeService dataScopeService;

    /** ADMIN, or the TEACHER of the class; an unknown id answers 403 like someone else's. */
    public Clazz readableClass(String classId) {
        dataScopeService.checkClassAccess(classId);
        return classRepository.findById(classId).orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }

    /** Only the class's own teacher may create or change its homework, tests and monthly comments. */
    public Clazz ownClass(String classId) {
        User me = currentUserProvider.getCurrentUser();
        if (me.getRole() != Role.TEACHER || !classRepository.existsByIdAndTeacherUserId(classId, me.getId())) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        return classRepository.findById(classId).orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }

    public boolean isOwnClass(Clazz clazz) {
        User me = currentUserProvider.getCurrentUser();
        return me.getRole() == Role.TEACHER && clazz.getTeacher().getUser().getId().equals(me.getId());
    }

    public Teacher currentTeacher() {
        return teacherRepository.findByUserId(currentUserProvider.getCurrentUser().getId())
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }

    /** The class's students on that day (joined, not left, not on hold since before), by name. */
    public List<Student> studentsOn(String classId, LocalDate date) {
        return enrollmentRepository.findByClassId(classId, EnumSet.allOf(EnrollmentStatus.class)).stream()
                .filter(e -> Rosters.inClassOn(e, date))
                .map(Enrollment::getStudent)
                .distinct()
                .sorted(Comparator.comparing(Student::getFullName))
                .toList();
    }

    /** The class's students at any time in [from, to]: joined by the end, not left before the start. */
    public List<Student> studentsDuring(String classId, LocalDate from, LocalDate to) {
        return enrollmentRepository.findByClassId(classId, EnumSet.allOf(EnrollmentStatus.class)).stream()
                .filter(e -> !e.getJoinedAt().isAfter(to))
                .filter(e -> e.getStatus() != EnrollmentStatus.LEFT || e.getLeftAt() == null || e.getLeftAt().isAfter(from))
                .map(Enrollment::getStudent)
                .distinct()
                .sorted(Comparator.comparing(Student::getFullName))
                .toList();
    }

    /** Adds students that already have data (they stay on the sheet even after leaving), keeping name order. */
    public static List<Student> withExisting(List<Student> roster, Collection<Student> existing) {
        Map<String, Student> all = new LinkedHashMap<>();
        roster.forEach(s -> all.put(s.getId(), s));
        existing.forEach(s -> all.putIfAbsent(s.getId(), s));
        return all.values().stream().sorted(Comparator.comparing(Student::getFullName)).toList();
    }

    /** A score between 0 and max with at most one decimal (spec: shown with one decimal). */
    public static BigDecimal checkScore(BigDecimal score, BigDecimal max) {
        if (score == null || score.signum() < 0 || score.compareTo(max) > 0 || score.stripTrailingZeros().scale() > 1) {
            throw new AppException(ErrorCode.SCORE_INVALID);
        }
        return score.setScale(1);
    }

    public static BigDecimal checkMaxScore(BigDecimal max) {
        if (max == null || max.signum() <= 0 || max.compareTo(MAX_ALLOWED) > 0 || max.stripTrailingZeros().scale() > 1) {
            throw new AppException(ErrorCode.MAX_SCORE_INVALID);
        }
        return max.setScale(1);
    }

    /** "7,5/10" as written in Vietnamese. */
    public static String scoreText(BigDecimal score, BigDecimal max) {
        return score.setScale(1).toPlainString().replace('.', ',') + "/" + max.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
