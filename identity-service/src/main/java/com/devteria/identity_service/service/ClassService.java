package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.request.ClassRequest;
import com.devteria.identity_service.dto.request.ClassUpdateRequest;
import com.devteria.identity_service.dto.response.ClassDTO;
import com.devteria.identity_service.dto.response.EnrollmentDTO;
import com.devteria.identity_service.dto.response.PageDTO;
import com.devteria.identity_service.dto.response.ScheduleEntryDTO;
import com.devteria.identity_service.entity.*;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.enums.ClassStatus;
import com.devteria.identity_service.enums.EnrollmentStatus;
import com.devteria.identity_service.enums.TeacherStatus;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.*;
import com.devteria.identity_service.service.AuditSnapshots.ClassSnapshot;
import com.devteria.identity_service.service.AuditSnapshots.EnrollmentSnapshot;
import com.devteria.identity_service.service.AuditSnapshots.TeachingRegistrationSnapshot;
import com.devteria.identity_service.service.Schedules.Slot;
import com.devteria.identity_service.util.Texts;
import jakarta.persistence.criteria.Predicate;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

/**
 * AD-05: open, edit and close classes with a fixed weekly schedule (BR-04). Admin only. Since 2026-12-18 a class is
 * opened from a teacher's teaching registration, which gives its teacher, subject, level, dates and schedule.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('ADMIN')")
public class ClassService {
    ClassRepository classRepository;
    TeachingRegistrationRepository registrationRepository;
    EnrollmentRepository enrollmentRepository;
    ScheduleRules scheduleRules;
    SessionGenerator sessionGenerator;
    AuditService auditService;
    RowLocks rowLocks;
    Clock clock;

    /**
     * Opens a class from a teaching registration (beyond the spec, 2026-12-18): the class takes the registration's
     * teacher, subject, level, dates and weekly schedule. A registration opens one class at most.
     */
    @Transactional
    public ClassDTO createClass(ClassRequest request) {
        TeachingRegistration registration = rowLocks.lock(TeachingRegistration.class, request.registrationId())
                .orElseThrow(() -> new AppException(ErrorCode.REGISTRATION_NOT_FOUND));
        if (registration.getClazz() != null) {
            throw new AppException(ErrorCode.REGISTRATION_USED);
        }
        if (registration.getEndDate().isBefore(LocalDate.now(clock))) {
            throw new AppException(ErrorCode.REGISTRATION_EXPIRED);
        }
        Subject subject = registration.getSubject();
        Level level = registration.getLevel();
        Teacher teacher = registration.getTeacher();
        rowLocks.refresh(teacher);
        Room room = lockRoom(request.roomId());
        List<Slot> slots = slotsOf(registration);
        checkTeacher(teacher, subject);
        checkStage(subject, level);
        checkBasics(registration.getStartDate(), registration.getEndDate(), request.maxStudents(), room, slots);
        scheduleRules.checkTeacherAndRoomFree(null, teacher.getId(), room.getId(), registration.getStartDate(),
                registration.getEndDate(), slots);

        Clazz clazz = Clazz.builder()
                .name(request.name().trim())
                .subject(subject)
                .level(level)
                .teacher(teacher)
                .room(room)
                .startDate(registration.getStartDate())
                .endDate(registration.getEndDate())
                .maxStudents(request.maxStudents())
                .build();
        replaceSchedules(clazz, slots);
        classRepository.save(clazz);
        auditService.record(AuditAction.CREATE, AuditService.CLASSES_TABLE, clazz.getId(), null, ClassSnapshot.of(clazz));

        TeachingRegistrationSnapshot before = TeachingRegistrationSnapshot.of(registration);
        registration.setClazz(clazz);
        registrationRepository.save(registration);
        auditService.record(AuditAction.UPDATE, AuditService.TEACHING_REGISTRATIONS_TABLE, registration.getId(), before,
                TeachingRegistrationSnapshot.of(registration));
        sessionGenerator.generateAhead(clazz.getId());
        return toDTO(clazz);
    }

    /** Edits a class that isn't closed: name, room and size. Its times come from its registration and stay. */
    @Transactional
    public ClassDTO updateClass(String classId, ClassUpdateRequest request) {
        Clazz clazz = lockClass(classId);
        if (clazz.isClosed()) {
            throw new AppException(ErrorCode.CLASS_CLOSED);
        }
        rowLocks.refresh(clazz.getTeacher());
        Room room = lockRoom(request.roomId());
        List<Slot> slots = Schedules.slots(clazz.getSchedules());
        checkBasics(clazz.getStartDate(), clazz.getEndDate(), request.maxStudents(), room, slots);
        long seated = enrollmentRepository.countByClazzIdAndStatusIn(classId, ScheduleRules.SEATED);
        if (request.maxStudents() < seated) {
            throw new AppException(ErrorCode.MAX_STUDENTS_BELOW_ENROLLED);
        }
        if (!room.getId().equals(clazz.getRoom().getId())) {
            scheduleRules.checkTeacherAndRoomFree(classId, clazz.getTeacher().getId(), room.getId(),
                    clazz.getStartDate(), clazz.getEndDate(), slots);
        }

        Teacher oldTeacher = clazz.getTeacher();
        Room oldRoom = clazz.getRoom();
        ClassSnapshot before = ClassSnapshot.of(clazz);
        clazz.setName(request.name().trim());
        clazz.setRoom(room);
        clazz.setMaxStudents(request.maxStudents());
        classRepository.save(clazz);
        auditService.record(AuditAction.UPDATE, AuditService.CLASSES_TABLE, classId, before, ClassSnapshot.of(clazz));
        sessionGenerator.onClassChanged(clazz, oldTeacher, oldRoom);
        return toDTO(clazz);
    }

    /** Closes the class. Students still in it leave it today. */
    @Transactional
    public ClassDTO closeClass(String classId) {
        Clazz clazz = lockClass(classId);
        if (clazz.isClosed()) {
            throw new AppException(ErrorCode.CLASS_CLOSED);
        }
        LocalDate today = LocalDate.now(clock);
        for (Enrollment enrollment : enrollmentRepository.findByClassId(classId, ScheduleRules.CURRENT)) {
            EnrollmentSnapshot before = EnrollmentSnapshot.of(enrollment);
            enrollment.setStatus(EnrollmentStatus.LEFT);
            enrollment.setLeftAt(today.isBefore(enrollment.getJoinedAt()) ? enrollment.getJoinedAt() : today);
            enrollmentRepository.save(enrollment);
            auditService.record(AuditAction.UPDATE, AuditService.ENROLLMENTS_TABLE, enrollment.getId(), before,
                    EnrollmentSnapshot.of(enrollment));
        }
        ClassSnapshot before = ClassSnapshot.of(clazz);
        clazz.setClosed(true);
        clazz.setClosedAt(clock.instant());
        classRepository.save(clazz);
        auditService.record(AuditAction.CLOSE, AuditService.CLASSES_TABLE, classId, before, ClassSnapshot.of(clazz));
        sessionGenerator.cancelUpcoming(clazz);
        return toDTO(clazz);
    }

    @Transactional(readOnly = true)
    public PageDTO<ClassDTO> getClasses(String query, ClassStatus status, String teacherId, String roomId,
                                        String subjectId, Pageable pageable) {
        LocalDate today = LocalDate.now(clock);
        Specification<Clazz> spec = (root, criteria, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            String text = Texts.trimToNull(query);
            if (text != null) {
                predicates.add(cb.like(cb.lower(root.get("name")), "%" + text.toLowerCase(Locale.ROOT) + "%"));
            }
            if (status != null) {
                predicates.add(switch (status) {
                    case CLOSED -> cb.isTrue(root.get("closed"));
                    case UPCOMING -> cb.and(cb.isFalse(root.get("closed")), cb.greaterThan(root.get("startDate"), today));
                    case ACTIVE -> cb.and(cb.isFalse(root.get("closed")),
                            cb.lessThanOrEqualTo(root.get("startDate"), today));
                });
            }
            if (teacherId != null && !teacherId.isBlank()) {
                predicates.add(cb.equal(root.get("teacher").get("id"), teacherId));
            }
            if (roomId != null && !roomId.isBlank()) {
                predicates.add(cb.equal(root.get("room").get("id"), roomId));
            }
            if (subjectId != null && !subjectId.isBlank()) {
                predicates.add(cb.equal(root.get("subject").get("id"), subjectId));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return PageDTO.of(classRepository.findAll(spec, pageable), this::toDTO);
    }

    @Transactional(readOnly = true)
    public ClassDTO getClass(String classId) {
        return toDTO(findClass(classId));
    }

    /** The class's students; with history, also those who left. */
    @Transactional(readOnly = true)
    public List<EnrollmentDTO> getClassStudents(String classId, boolean withHistory) {
        findClass(classId);
        var statuses = withHistory ? EnumSet.allOf(EnrollmentStatus.class) : ScheduleRules.CURRENT;
        return enrollmentRepository.findByClassId(classId, statuses).stream().map(EnrollmentDTO::of).toList();
    }

    /** The weekly timetable of open classes, by room or by teacher (both filters optional). */
    @Transactional(readOnly = true)
    public List<ScheduleEntryDTO> getTimetable(String roomId, String teacherId) {
        LocalDate today = LocalDate.now(clock);
        return classRepository.findAllOpen().stream()
                .filter(c -> roomId == null || roomId.isBlank() || c.getRoom().getId().equals(roomId))
                .filter(c -> teacherId == null || teacherId.isBlank() || c.getTeacher().getId().equals(teacherId))
                .flatMap(c -> c.getSchedules().stream().map(s -> ScheduleEntryDTO.of(c, s, today)))
                .sorted(Comparator.comparingInt(ScheduleEntryDTO::weekday)
                        .thenComparing(ScheduleEntryDTO::startTime)
                        .thenComparing(ScheduleEntryDTO::roomName))
                .toList();
    }

    ClassDTO toDTO(Clazz clazz) {
        long seated = clazz.getId() == null ? 0
                : enrollmentRepository.countByClazzIdAndStatusIn(clazz.getId(), ScheduleRules.SEATED);
        return ClassDTO.of(clazz, seated, LocalDate.now(clock));
    }

    /** The teacher still works here and can teach the subject. */
    static void checkTeacher(Teacher teacher, Subject subject) {
        if (teacher.getStatus() != TeacherStatus.ACTIVE) {
            throw new AppException(ErrorCode.TEACHER_INACTIVE);
        }
        if (teacher.getSubjects().stream().noneMatch(s -> s.getId().equals(subject.getId()))) {
            throw new AppException(ErrorCode.TEACHER_SUBJECT_MISMATCH);
        }
    }

    /** Beyond the spec: a level with a school stage (THCS/THPT) only takes subjects of that stage or without one. */
    static void checkStage(Subject subject, Level level) {
        if (level.getGrade() != null && subject.getGrade() != null && level.getGrade() != subject.getGrade()) {
            throw new AppException(ErrorCode.SUBJECT_GRADE_MISMATCH);
        }
    }

    private static void checkBasics(LocalDate start, LocalDate end, int maxStudents, Room room, List<Slot> slots) {
        if (end.isBefore(start)) {
            throw new AppException(ErrorCode.DATE_RANGE_INVALID);
        }
        if (maxStudents > room.getCapacity()) {
            throw new AppException(ErrorCode.MAX_STUDENTS_EXCEEDS_ROOM);
        }
        Schedules.validate(slots);
    }

    /** The weekly slots of a registration: each weekday at its time of day. */
    static List<Slot> slotsOf(TeachingRegistration registration) {
        return registration.getWeekdays().stream()
                .map(d -> new Slot(d, registration.getStartTime(), registration.getEndTime()))
                .toList();
    }

    private static void replaceSchedules(Clazz clazz, List<Slot> slots) {
        clazz.getSchedules().clear();
        slots.stream()
                .sorted(Comparator.comparingInt(Slot::weekday).thenComparing(Slot::start))
                .forEach(slot -> clazz.getSchedules().add(ClassSchedule.builder()
                        .clazz(clazz)
                        .weekday(slot.weekday())
                        .startTime(slot.start())
                        .endTime(slot.end())
                        .build()));
    }

    Clazz findClass(String id) {
        return classRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.CLASS_NOT_FOUND));
    }

    private Clazz lockClass(String id) {
        return rowLocks.lock(Clazz.class, id).orElseThrow(() -> new AppException(ErrorCode.CLASS_NOT_FOUND));
    }

    private Room lockRoom(String id) {
        return rowLocks.lock(Room.class, id).orElseThrow(() -> new AppException(ErrorCode.ROOM_NOT_FOUND));
    }
}
