package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppSessionProperties;
import com.devteria.identity_service.dto.request.TeachingRegistrationRequest;
import com.devteria.identity_service.dto.response.TeachingRegistrationDTO;
import com.devteria.identity_service.entity.Level;
import com.devteria.identity_service.entity.Subject;
import com.devteria.identity_service.entity.Teacher;
import com.devteria.identity_service.entity.TeachingRegistration;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.enums.RegistrationStatus;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.LevelRepository;
import com.devteria.identity_service.repository.SubjectRepository;
import com.devteria.identity_service.repository.TeacherRepository;
import com.devteria.identity_service.repository.TeachingRegistrationRepository;
import com.devteria.identity_service.security.CurrentUserProvider;
import com.devteria.identity_service.service.AuditSnapshots.TeachingRegistrationSnapshot;
import com.devteria.identity_service.service.Schedules.Clash;
import com.devteria.identity_service.service.Schedules.Slot;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

/**
 * Teaching registrations (added beyond the spec, 2026-12-18). A teacher registers when they can teach: a level, a
 * subject they teach, a time of day and the weekdays (one session a week each), from a date to a date at most
 * {@code app.sessions.registration-months-ahead} months from today. Teachers manage their own; the Admin sees and
 * manages everyone's. A registration a class was opened from can no longer be changed or deleted.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
public class TeachingRegistrationService {
    TeachingRegistrationRepository registrationRepository;
    TeacherRepository teacherRepository;
    LevelRepository levelRepository;
    SubjectRepository subjectRepository;
    CurrentUserProvider currentUserProvider;
    AuditService auditService;
    RowLocks rowLocks;
    AppSessionProperties properties;
    Clock clock;

    /** A teacher sees their own; the Admin sees all, optionally one teacher's or one status. */
    @Transactional(readOnly = true)
    public List<TeachingRegistrationDTO> list(String teacherId, RegistrationStatus status) {
        LocalDate today = LocalDate.now(clock);
        String onlyTeacher = isAdmin() ? blankToNull(teacherId) : currentTeacher().getId();
        return registrationRepository.findAllWithDetails().stream()
                .filter(r -> onlyTeacher == null || r.getTeacher().getId().equals(onlyTeacher))
                .map(r -> TeachingRegistrationDTO.of(r, today))
                .filter(r -> status == null || r.status() == status)
                .toList();
    }

    @Transactional
    public TeachingRegistrationDTO create(TeachingRegistrationRequest request) {
        Teacher teacher = isAdmin() ? findTeacher(request.teacherId()) : currentTeacher();
        TeachingRegistration registration = TeachingRegistration.builder().teacher(teacher).build();
        apply(registration, request);
        registrationRepository.save(registration);
        auditService.record(AuditAction.CREATE, AuditService.TEACHING_REGISTRATIONS_TABLE, registration.getId(), null,
                TeachingRegistrationSnapshot.of(registration));
        return TeachingRegistrationDTO.of(registration, LocalDate.now(clock));
    }

    @Transactional
    public TeachingRegistrationDTO update(String id, TeachingRegistrationRequest request) {
        TeachingRegistration registration = findEditable(id);
        TeachingRegistrationSnapshot before = TeachingRegistrationSnapshot.of(registration);
        if (isAdmin() && blankToNull(request.teacherId()) != null) {
            registration.setTeacher(findTeacher(request.teacherId()));
        }
        apply(registration, request);
        registrationRepository.save(registration);
        auditService.record(AuditAction.UPDATE, AuditService.TEACHING_REGISTRATIONS_TABLE, id, before,
                TeachingRegistrationSnapshot.of(registration));
        return TeachingRegistrationDTO.of(registration, LocalDate.now(clock));
    }

    @Transactional
    public void delete(String id) {
        TeachingRegistration registration = findEditable(id);
        registrationRepository.delete(registration);
        auditService.record(AuditAction.DELETE, AuditService.TEACHING_REGISTRATIONS_TABLE, id,
                TeachingRegistrationSnapshot.of(registration), null);
    }

    private void apply(TeachingRegistration registration, TeachingRegistrationRequest request) {
        Teacher teacher = registration.getTeacher();
        Level level = levelRepository.findById(request.levelId())
                .orElseThrow(() -> new AppException(ErrorCode.LEVEL_NOT_FOUND));
        Subject subject = subjectRepository.findById(request.subjectId())
                .orElseThrow(() -> new AppException(ErrorCode.SUBJECT_NOT_FOUND));
        ClassService.checkTeacher(teacher, subject);
        ClassService.checkStage(subject, level);

        TreeSet<Integer> weekdays = new TreeSet<>(request.weekdays());
        List<Slot> slots = weekdays.stream().map(d -> new Slot(d, request.startTime(), request.endTime())).toList();
        Schedules.validate(slots);

        LocalDate today = LocalDate.now(clock);
        if (request.startDate().isBefore(today)) {
            throw new AppException(ErrorCode.REGISTRATION_IN_PAST, "Ngày bắt đầu không được trước hôm nay.");
        }
        if (request.endDate().isBefore(request.startDate())) {
            throw new AppException(ErrorCode.DATE_RANGE_INVALID);
        }
        int months = properties.registrationMonthsAhead();
        LocalDate latest = today.plusMonths(months);
        if (request.endDate().isAfter(latest)) {
            throw new AppException(ErrorCode.REGISTRATION_TOO_FAR,
                    "Chỉ đăng ký trước tối đa %d tháng: ngày kết thúc muộn nhất là %s."
                            .formatted(months, Schedules.formatDate(latest)));
        }
        checkNoOverlap(registration, teacher, request.startDate(), request.endDate(), slots);

        registration.setLevel(level);
        registration.setSubject(subject);
        registration.setStartTime(request.startTime());
        registration.setEndTime(request.endTime());
        registration.getWeekdays().clear();
        registration.getWeekdays().addAll(weekdays);
        registration.setStartDate(request.startDate());
        registration.setEndDate(request.endDate());
    }

    /** The same teacher cannot register two times that meet on the same weekday while both run. */
    private void checkNoOverlap(TeachingRegistration registration, Teacher teacher, LocalDate from, LocalDate to,
                                List<Slot> slots) {
        String self = registration.getId() == null ? "" : registration.getId();
        for (TeachingRegistration other : registrationRepository.findOverlapping(teacher.getId(), self, from, to)) {
            List<Slot> otherSlots = other.getWeekdays().stream()
                    .map(d -> new Slot(d, other.getStartTime(), other.getEndTime())).toList();
            Optional<Clash> clash = Schedules.findClash(from, to, slots, other.getStartDate(), other.getEndDate(),
                    otherSlots);
            if (clash.isPresent()) {
                throw new AppException(ErrorCode.REGISTRATION_OVERLAP,
                        "Giáo viên đã đăng ký dạy %s (%s · %s) từ %s đến %s.".formatted(
                                clash.get().otherSlot().label(), other.getSubject().getName(), other.getLevel().getName(),
                                Schedules.formatDate(other.getStartDate()), Schedules.formatDate(other.getEndDate())));
            }
        }
    }

    /** Teachers may change only their own; nobody may change one a class was opened from. */
    private TeachingRegistration findEditable(String id) {
        TeachingRegistration registration = rowLocks.lock(TeachingRegistration.class, id)
                .orElseThrow(() -> new AppException(ErrorCode.REGISTRATION_NOT_FOUND));
        if (!isAdmin() && !registration.getTeacher().getId().equals(currentTeacher().getId())) {
            // Someone else's answers like an unknown one.
            throw new AppException(ErrorCode.REGISTRATION_NOT_FOUND);
        }
        if (registration.getClazz() != null) {
            throw new AppException(ErrorCode.REGISTRATION_USED);
        }
        return registration;
    }

    private boolean isAdmin() {
        return currentUserProvider.getCurrentUser().getRole() == Role.ADMIN;
    }

    private Teacher currentTeacher() {
        return teacherRepository.findByUserId(currentUserProvider.getCurrentUser().getId())
                .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
    }

    private Teacher findTeacher(String id) {
        if (blankToNull(id) == null) {
            throw new AppException(ErrorCode.FIELD_REQUIRED, "Chọn giáo viên");
        }
        return teacherRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
