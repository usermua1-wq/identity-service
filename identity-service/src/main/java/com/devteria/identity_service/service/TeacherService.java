package com.devteria.identity_service.service;

import com.devteria.identity_service.entity.Room;
import com.devteria.identity_service.dto.request.TeacherDeactivationRequest;
import com.devteria.identity_service.dto.request.TeacherRequest;
import com.devteria.identity_service.dto.request.UserCreationRequest;
import com.devteria.identity_service.dto.request.UserUpdateRequest;
import com.devteria.identity_service.dto.response.PageDTO;
import com.devteria.identity_service.dto.response.TeacherCredentialDTO;
import com.devteria.identity_service.dto.response.TeacherDTO;
import com.devteria.identity_service.dto.response.UserCredentialDTO;
import com.devteria.identity_service.entity.Clazz;
import com.devteria.identity_service.entity.Subject;
import com.devteria.identity_service.entity.Teacher;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.TeacherStatus;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.ClassRepository;
import com.devteria.identity_service.repository.SubjectRepository;
import com.devteria.identity_service.repository.TeacherRepository;
import com.devteria.identity_service.repository.UserRepository;
import com.devteria.identity_service.service.AuditSnapshots.ClassSnapshot;
import com.devteria.identity_service.service.AuditSnapshots.TeacherSnapshot;
import com.devteria.identity_service.util.Texts;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * AD-04: teacher profiles. Creating a teacher also creates its TEACHER account. A teacher who stops working
 * becomes INACTIVE and the account is locked; the data stays (BR-14).
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('ADMIN')")
public class TeacherService {
    TeacherRepository teacherRepository;
    SubjectRepository subjectRepository;
    UserRepository userRepository;
    ClassRepository classRepository;
    UserService userService;
    ScheduleRules scheduleRules;
    SessionGenerator sessionGenerator;
    AuditService auditService;
    RowLocks rowLocks;

    @Transactional
    public TeacherCredentialDTO createTeacher(TeacherRequest request) {
        String phone = Texts.trimToNull(request.phone());
        String email = Texts.trimToNull(request.email());
        if (phone == null && email == null) {
            throw new AppException(ErrorCode.CONTACT_REQUIRED);
        }
        Set<Subject> subjects = findSubjects(request.subjectIds());
        UserCredentialDTO account = userService.createUser(UserCreationRequest.builder()
                .username(phone != null ? phone : email)
                .role(Role.TEACHER)
                .fullName(request.fullName())
                .phone(phone)
                .email(email)
                .build());
        User user = userRepository.findById(account.getUser().getId()).orElseThrow();

        Teacher teacher = teacherRepository.save(Teacher.builder()
                .user(user)
                .subjects(subjects)
                .type(request.type())
                .status(TeacherStatus.ACTIVE)
                .build());
        auditService.record(AuditAction.CREATE, AuditService.TEACHERS_TABLE, teacher.getId(), null,
                TeacherSnapshot.of(teacher));
        return new TeacherCredentialDTO(TeacherDTO.of(teacher), account.getTemporaryPassword());
    }

    /** Edits the profile. Name and contact are saved on the account; the username doesn't change. */
    @Transactional
    public TeacherDTO updateTeacher(String teacherId, TeacherRequest request) {
        Teacher teacher = findTeacher(teacherId);
        if (Texts.trimToNull(request.phone()) == null && Texts.trimToNull(request.email()) == null) {
            throw new AppException(ErrorCode.CONTACT_REQUIRED);
        }
        Set<Subject> subjects = findSubjects(request.subjectIds());
        userService.updateUser(teacher.getUser().getId(), UserUpdateRequest.builder()
                .fullName(request.fullName())
                .phone(request.phone())
                .email(request.email())
                .build());

        TeacherSnapshot before = TeacherSnapshot.of(teacher);
        teacher.getSubjects().clear();
        teacher.getSubjects().addAll(subjects);
        teacher.setType(request.type());
        teacherRepository.save(teacher);
        auditService.record(AuditAction.UPDATE, AuditService.TEACHERS_TABLE, teacherId, before,
                TeacherSnapshot.of(teacher));
        return TeacherDTO.of(teacher);
    }

    @Transactional(readOnly = true)
    public PageDTO<TeacherDTO> getTeachers(String query, TeacherStatus status, String subjectId, Pageable pageable) {
        Specification<Teacher> spec = (root, criteria, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            Join<Teacher, User> user = root.join("user");
            String text = Texts.trimToNull(query);
            if (text != null) {
                String like = "%" + text.toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(user.get("fullName")), like),
                        cb.like(cb.lower(user.get("phone")), like),
                        cb.like(cb.lower(user.get("email")), like),
                        cb.like(cb.lower(user.get("username")), like)));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (subjectId != null && !subjectId.isBlank()) {
                criteria.distinct(true);
                predicates.add(cb.equal(root.join("subjects").get("id"), subjectId));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return PageDTO.of(teacherRepository.findAll(spec, pageable), TeacherDTO::of);
    }

    @Transactional(readOnly = true)
    public TeacherDTO getTeacher(String teacherId) {
        return TeacherDTO.of(findTeacher(teacherId));
    }

    /**
     * The teacher stops working at the center. Every class the teacher still teaches (not closed) must be handed
     * to a replacement teacher in the same request; the replacement must be active, teach the subject and be free
     * at those times (BR-04). Then the profile becomes INACTIVE and the account is locked.
     */
    @Transactional
    public TeacherDTO deactivateTeacher(String teacherId, TeacherDeactivationRequest request) {
        Teacher teacher = findTeacher(teacherId);
        Map<String, String> replacements = request == null || request.replacements() == null
                ? Map.of() : request.replacements();
        lockForHandover(teacher, replacements.values());
        if (teacher.getStatus() == TeacherStatus.INACTIVE) {
            throw new AppException(ErrorCode.TEACHER_INACTIVE);
        }
        // Read again after the locks: a class may have been opened or closed while waiting.
        List<Clazz> openClasses = classRepository.findOpenByTeacherId(teacherId);
        List<String> missing = openClasses.stream()
                .filter(c -> Texts.trimToNull(replacements.get(c.getId())) == null)
                .map(Clazz::getName)
                .toList();
        if (!missing.isEmpty()) {
            throw new AppException(ErrorCode.REPLACEMENT_REQUIRED,
                    "Cần chọn giáo viên thay thế cho lớp: " + String.join(", ", missing) + ".");
        }

        for (Clazz clazz : openClasses) {
            Teacher replacement = findTeacher(replacements.get(clazz.getId()));
            if (replacement.getId().equals(teacherId)) {
                throw new AppException(ErrorCode.TEACHER_INACTIVE);
            }
            ClassService.checkTeacher(replacement, clazz.getSubject());
            scheduleRules.checkTeacherAndRoomFree(clazz.getId(), replacement.getId(), clazz.getRoom().getId(),
                    clazz.getStartDate(), clazz.getEndDate(), Schedules.slots(clazz.getSchedules()));
            ClassSnapshot before = ClassSnapshot.of(clazz);
            clazz.setTeacher(replacement);
            sessionGenerator.onClassChanged(clazz, teacher, clazz.getRoom());
            classRepository.saveAndFlush(clazz);
            auditService.record(AuditAction.UPDATE, AuditService.CLASSES_TABLE, clazz.getId(), before,
                    ClassSnapshot.of(clazz));
        }

        sessionGenerator.handBackSessions(teacher);
        TeacherSnapshot before = TeacherSnapshot.of(teacher);
        teacher.setStatus(TeacherStatus.INACTIVE);
        teacherRepository.save(teacher);
        auditService.record(AuditAction.DEACTIVATE, AuditService.TEACHERS_TABLE, teacherId, before,
                TeacherSnapshot.of(teacher));
        userService.lockUser(teacher.getUser().getId());
        return TeacherDTO.of(teacher);
    }

    /** The teacher works at the center again: the profile becomes ACTIVE and the account is unlocked. */
    @Transactional
    public TeacherDTO activateTeacher(String teacherId) {
        Teacher teacher = findTeacher(teacherId);
        if (teacher.getStatus() == TeacherStatus.ACTIVE) {
            return TeacherDTO.of(teacher);
        }
        TeacherSnapshot before = TeacherSnapshot.of(teacher);
        teacher.setStatus(TeacherStatus.ACTIVE);
        teacherRepository.save(teacher);
        auditService.record(AuditAction.ACTIVATE, AuditService.TEACHERS_TABLE, teacherId, before,
                TeacherSnapshot.of(teacher));
        userService.unlockUser(teacher.getUser().getId());
        return TeacherDTO.of(teacher);
    }

    private Set<Subject> findSubjects(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return new HashSet<>();
        }
        Set<String> wanted = new HashSet<>(ids);
        List<Subject> found = subjectRepository.findAllById(wanted);
        if (found.size() != wanted.size()) {
            throw new AppException(ErrorCode.SUBJECT_NOT_FOUND);
        }
        return found.stream().collect(Collectors.toCollection(HashSet::new));
    }

    /** Classes, then teachers, then rooms, each in id order (see RowLocks). */
    private void lockForHandover(Teacher teacher, Collection<String> replacementIds) {
        List<Clazz> classes = classRepository.findOpenByTeacherId(teacher.getId());
        rowLocks.lockAll(Clazz.class, classes.stream().map(Clazz::getId).toList());
        Set<String> teacherIds = replacementIds.stream().filter(Objects::nonNull)
                .collect(Collectors.toCollection(HashSet::new));
        teacherIds.add(teacher.getId());
        rowLocks.lockAll(Teacher.class, teacherIds);
        rowLocks.lockAll(Room.class, classes.stream().map(c -> c.getRoom().getId()).toList());
    }

    private Teacher findTeacher(String id) {
        if (id == null) {
            throw new AppException(ErrorCode.TEACHER_NOT_FOUND);
        }
        return teacherRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
    }
}
