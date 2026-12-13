package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.request.ClassRequest;
import com.devteria.identity_service.dto.request.ScheduleSlotRequest;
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

/** AD-05: open, edit and close classes with a fixed weekly schedule (BR-04). Admin only. */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('ADMIN')")
public class ClassService {
    ClassRepository classRepository;
    SubjectRepository subjectRepository;
    LevelRepository levelRepository;
    TeacherRepository teacherRepository;
    RoomRepository roomRepository;
    EnrollmentRepository enrollmentRepository;
    ScheduleRules scheduleRules;
    SessionGenerator sessionGenerator;
    AuditService auditService;
    Clock clock;

    @Transactional
    public ClassDTO createClass(ClassRequest request) {
        Subject subject = findSubject(request.subjectId());
        Level level = findLevel(request.levelId());
        Teacher teacher = findTeacher(request.teacherId());
        Room room = findRoom(request.roomId());
        List<Slot> slots = toSlots(request.schedules());
        checkTeacher(teacher, subject);
        checkStage(subject, level);
        checkBasics(request, room, slots);
        scheduleRules.checkTeacherAndRoomFree(null, teacher.getId(), room.getId(), request.startDate(),
                request.endDate(), slots);

        Clazz clazz = Clazz.builder()
                .name(request.name().trim())
                .subject(subject)
                .level(level)
                .teacher(teacher)
                .room(room)
                .startDate(request.startDate())
                .endDate(request.endDate())
                .maxStudents(request.maxStudents())
                .build();
        replaceSchedules(clazz, slots);
        classRepository.save(clazz);
        auditService.record(AuditAction.CREATE, AuditService.CLASSES_TABLE, clazz.getId(), null, ClassSnapshot.of(clazz));
        sessionGenerator.generateAhead(clazz.getId());
        return toDTO(clazz);
    }

    /**
     * Edits a class that isn't closed. When the dates or the schedule change, every student in the class
     * must still have no time clash with their other classes (BR-03).
     */
    @Transactional
    public ClassDTO updateClass(String classId, ClassRequest request) {
        Clazz clazz = findClass(classId);
        if (clazz.isClosed()) {
            throw new AppException(ErrorCode.CLASS_CLOSED);
        }
        Subject subject = findSubject(request.subjectId());
        Level level = findLevel(request.levelId());
        Teacher teacher = findTeacher(request.teacherId());
        Room room = findRoom(request.roomId());
        List<Slot> slots = toSlots(request.schedules());
        if (!teacher.getId().equals(clazz.getTeacher().getId()) || !subject.getId().equals(clazz.getSubject().getId())) {
            checkTeacher(teacher, subject);
        }
        if (!subject.getId().equals(clazz.getSubject().getId()) || !level.getId().equals(clazz.getLevel().getId())) {
            checkStage(subject, level);
        }
        checkBasics(request, room, slots);
        long seated = enrollmentRepository.countByClazzIdAndStatusIn(classId, ScheduleRules.SEATED);
        if (request.maxStudents() < seated) {
            throw new AppException(ErrorCode.MAX_STUDENTS_BELOW_ENROLLED);
        }
        scheduleRules.checkTeacherAndRoomFree(classId, teacher.getId(), room.getId(), request.startDate(),
                request.endDate(), slots);
        boolean timesChanged = !request.startDate().equals(clazz.getStartDate())
                || !request.endDate().equals(clazz.getEndDate())
                || !sameSlots(Schedules.slots(clazz.getSchedules()), slots);
        if (timesChanged) {
            for (Enrollment enrollment : enrollmentRepository.findByClassId(classId, ScheduleRules.SEATED)) {
                Student student = enrollment.getStudent();
                scheduleRules.checkStudentFree(student.getId(), student.getFullName(),
                        ScheduleRules.later(request.startDate(), enrollment.getJoinedAt()), request.endDate(), slots,
                        classId, null);
            }
        }

        Teacher oldTeacher = clazz.getTeacher();
        Room oldRoom = clazz.getRoom();
        ClassSnapshot before = ClassSnapshot.of(clazz);
        clazz.setName(request.name().trim());
        clazz.setSubject(subject);
        clazz.setLevel(level);
        clazz.setTeacher(teacher);
        clazz.setRoom(room);
        clazz.setStartDate(request.startDate());
        clazz.setEndDate(request.endDate());
        clazz.setMaxStudents(request.maxStudents());
        if (timesChanged) {
            replaceSchedules(clazz, slots);
        }
        classRepository.save(clazz);
        auditService.record(AuditAction.UPDATE, AuditService.CLASSES_TABLE, classId, before, ClassSnapshot.of(clazz));
        sessionGenerator.onClassChanged(clazz, oldTeacher, oldRoom);
        return toDTO(clazz);
    }

    /** Closes the class. Students still in it leave it today. */
    @Transactional
    public ClassDTO closeClass(String classId) {
        Clazz clazz = findClass(classId);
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

    private static void checkBasics(ClassRequest request, Room room, List<Slot> slots) {
        if (request.endDate().isBefore(request.startDate())) {
            throw new AppException(ErrorCode.DATE_RANGE_INVALID);
        }
        if (request.maxStudents() > room.getCapacity()) {
            throw new AppException(ErrorCode.MAX_STUDENTS_EXCEEDS_ROOM);
        }
        Schedules.validate(slots);
    }

    private static List<Slot> toSlots(List<ScheduleSlotRequest> requests) {
        return requests.stream().map(r -> new Slot(r.weekday(), r.startTime(), r.endTime())).toList();
    }

    private static boolean sameSlots(List<Slot> a, List<Slot> b) {
        Comparator<Slot> order = Comparator.comparingInt(Slot::weekday).thenComparing(Slot::start);
        return a.stream().sorted(order).toList().equals(b.stream().sorted(order).toList());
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

    private Subject findSubject(String id) {
        return subjectRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.SUBJECT_NOT_FOUND));
    }

    private Level findLevel(String id) {
        return levelRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.LEVEL_NOT_FOUND));
    }

    private Teacher findTeacher(String id) {
        return teacherRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
    }

    private Room findRoom(String id) {
        return roomRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.ROOM_NOT_FOUND));
    }
}
