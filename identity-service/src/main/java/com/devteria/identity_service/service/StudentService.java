package com.devteria.identity_service.service;

import com.devteria.identity_service.entity.SystemLock;
import com.devteria.identity_service.dto.request.FamilyAccountRequest;
import com.devteria.identity_service.dto.request.StudentRequest;
import com.devteria.identity_service.dto.request.UserCreationRequest;
import com.devteria.identity_service.dto.response.EnrollmentDTO;
import com.devteria.identity_service.dto.response.PageDTO;
import com.devteria.identity_service.dto.response.StudentDTO;
import com.devteria.identity_service.dto.response.UserCredentialDTO;
import com.devteria.identity_service.dto.response.UserDTO;
import com.devteria.identity_service.entity.AccountStudent;
import com.devteria.identity_service.entity.Student;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.StudentStatus;
import com.devteria.identity_service.enums.SubjectGrade;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.mapper.UserMapper;
import com.devteria.identity_service.repository.AccountStudentRepository;
import com.devteria.identity_service.repository.EnrollmentRepository;
import com.devteria.identity_service.repository.LevelRepository;
import com.devteria.identity_service.repository.SchoolRepository;
import com.devteria.identity_service.repository.StudentRepository;
import com.devteria.identity_service.repository.UserRepository;
import com.devteria.identity_service.service.AuditSnapshots.AccountStudentSnapshot;
import com.devteria.identity_service.service.AuditSnapshots.StudentSnapshot;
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

import java.time.LocalDate;
import java.util.*;

/**
 * AD-07: student profiles, and AD-02: linking FAMILY accounts to students. Admin only.
 * Students are never deleted (BR-14); they become INACTIVE once they are in no class.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('ADMIN')")
public class StudentService {
    private static final String CODE_PREFIX = "HS";

    StudentRepository studentRepository;
    LevelRepository levelRepository;
    SchoolRepository schoolRepository;
    EnrollmentRepository enrollmentRepository;
    AccountStudentRepository accountStudentRepository;
    UserRepository userRepository;
    UserService userService;
    UserMapper userMapper;
    AuditService auditService;
    RowLocks rowLocks;

    @Transactional
    public StudentDTO createStudent(StudentRequest request) {
        rowLocks.system(SystemLock.Name.STUDENT_CODE);
        Student student = Student.builder()
                .code(nextCode())
                .status(StudentStatus.ACTIVE)
                .build();
        apply(student, request);
        studentRepository.save(student);
        auditService.record(AuditAction.CREATE, AuditService.STUDENTS_TABLE, student.getId(), null,
                StudentSnapshot.of(student));
        return StudentDTO.of(student);
    }

    @Transactional
    public StudentDTO updateStudent(String studentId, StudentRequest request) {
        // Enrolling takes the same lock, so nobody is enrolled while becoming INACTIVE.
        Student student = rowLocks.lock(Student.class, studentId)
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_FOUND));
        StudentStatus status = request.status() == null ? student.getStatus() : request.status();
        if (status == StudentStatus.INACTIVE && student.getStatus() == StudentStatus.ACTIVE
                && enrollmentRepository.existsByStudentIdAndStatusIn(studentId, ScheduleRules.CURRENT)) {
            throw new AppException(ErrorCode.STUDENT_HAS_ENROLLMENTS);
        }
        StudentSnapshot before = StudentSnapshot.of(student);
        apply(student, request);
        student.setStatus(status);
        studentRepository.save(student);
        auditService.record(AuditAction.UPDATE, AuditService.STUDENTS_TABLE, studentId, before,
                StudentSnapshot.of(student));
        return StudentDTO.of(student);
    }

    /** Search by name, code or parent phone (AD-07), optionally only one level, school or birth year. */
    @Transactional(readOnly = true)
    public PageDTO<StudentDTO> getStudents(String query, StudentStatus status, String levelId, SubjectGrade levelGrade,
                                           String schoolId, Integer birthYear, Pageable pageable) {
        Specification<Student> spec = (root, criteria, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            String text = Texts.trimToNull(query);
            if (text != null) {
                String like = "%" + text.toLowerCase(Locale.ROOT) + "%";
                String digits = text.replaceAll("[\\s.\\-]", "");
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("fullName")), like),
                        cb.like(cb.lower(root.get("code")), like),
                        cb.like(root.get("parentPhone"), "%" + digits + "%")));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (Texts.trimToNull(levelId) != null) {
                predicates.add(cb.equal(root.get("level").get("id"), levelId.trim()));
            }
            if (Texts.trimToNull(schoolId) != null) {
                predicates.add(cb.equal(root.get("school").get("id"), schoolId.trim()));
            }
            if (levelGrade != null) { // students whose level belongs to this school stage (THCS/THPT)
                predicates.add(cb.equal(root.get("level").get("grade"), levelGrade));
            }
            if (birthYear != null) {
                predicates.add(cb.between(root.get("dob"), LocalDate.of(birthYear, 1, 1), LocalDate.of(birthYear, 12, 31)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return PageDTO.of(studentRepository.findAll(spec, pageable), StudentDTO::of);
    }

    @Transactional(readOnly = true)
    public StudentDTO getStudent(String studentId) {
        return StudentDTO.of(findStudent(studentId));
    }

    /** All enrollments of the student, newest first, including those that ended. */
    @Transactional(readOnly = true)
    public List<EnrollmentDTO> getEnrollments(String studentId) {
        findStudent(studentId);
        return enrollmentRepository.findAllByStudentId(studentId).stream().map(EnrollmentDTO::of).toList();
    }

    // ----- AD-02: FAMILY accounts -----

    @Transactional(readOnly = true)
    public List<UserDTO> getLinkedAccounts(String studentId) {
        findStudent(studentId);
        return accountStudentRepository.findByStudentId(studentId).stream()
                .map(link -> userMapper.toUserDTO(link.getUser()))
                .toList();
    }

    /**
     * Existing FAMILY accounts that match the student's parent phone and aren't linked yet, so the Admin links
     * the account a sibling already uses instead of creating a duplicate.
     */
    @Transactional(readOnly = true)
    public List<UserDTO> suggestAccounts(String studentId) {
        Student student = findStudent(studentId);
        String phone = Usernames.normalize(student.getParentPhone());
        if (phone == null) {
            return List.of();
        }
        Specification<User> spec = (root, criteria, cb) -> cb.and(
                cb.equal(root.get("role"), Role.FAMILY),
                cb.or(cb.equal(root.get("username"), phone), cb.equal(root.get("phone"), phone)));
        return userRepository.findAll(spec).stream()
                .filter(user -> !accountStudentRepository.existsByUserIdAndStudentId(user.getId(), studentId))
                .map(userMapper::toUserDTO)
                .toList();
    }

    @Transactional
    public UserDTO linkAccount(String studentId, String userId) {
        Student student = findStudent(studentId);
        User user = userRepository.findById(userId).orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        if (user.getRole() != Role.FAMILY) {
            throw new AppException(ErrorCode.NOT_FAMILY_ACCOUNT);
        }
        if (accountStudentRepository.existsByUserIdAndStudentId(userId, studentId)) {
            throw new AppException(ErrorCode.ALREADY_LINKED);
        }
        checkNoAccount(studentId);
        link(user, student);
        return userMapper.toUserDTO(user);
    }

    /** Creates a FAMILY account (username: the parent phone unless given) and links it to the student. */
    @Transactional
    public UserCredentialDTO createFamilyAccount(String studentId, FamilyAccountRequest request) {
        Student student = findStudent(studentId);
        checkNoAccount(studentId);
        String username = Texts.trimToNull(request == null ? null : request.username());
        if (username == null) {
            username = student.getParentPhone();
        }
        if (username == null) {
            throw new AppException(ErrorCode.FIELD_REQUIRED, "Nhập tên đăng nhập hoặc SĐT phụ huynh của học sinh");
        }
        String fullName = Texts.trimToNull(request == null ? null : request.fullName());
        UserCredentialDTO account = userService.createUser(UserCreationRequest.builder()
                .username(username)
                .role(Role.FAMILY)
                .fullName(fullName != null ? fullName : student.getParentName())
                .build());
        User user = userRepository.findById(account.getUser().getId()).orElseThrow();
        link(user, student);
        return account;
    }

    @Transactional
    public void unlinkAccount(String studentId, String userId) {
        AccountStudent link = accountStudentRepository.findByUserIdAndStudentId(userId, studentId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        accountStudentRepository.delete(link);
        auditService.record(AuditAction.UNLINK, AuditService.ACCOUNT_STUDENTS_TABLE, String.valueOf(link.getId()),
                new AccountStudentSnapshot(userId, studentId), null);
    }

    /**
     * Beyond the spec (user's decision, 2026-12-16): a student has at most one family account; another can be linked
     * only after unlinking it. One account may still have several children. Older rows with more are left as they are.
     */
    private void checkNoAccount(String studentId) {
        if (accountStudentRepository.existsByStudentId(studentId)) {
            throw new AppException(ErrorCode.STUDENT_HAS_ACCOUNT);
        }
    }

    private void link(User user, Student student) {
        AccountStudent link = accountStudentRepository.save(AccountStudent.builder().user(user).student(student).build());
        auditService.record(AuditAction.LINK, AuditService.ACCOUNT_STUDENTS_TABLE, String.valueOf(link.getId()), null,
                new AccountStudentSnapshot(user.getId(), student.getId()));
    }

    private void apply(Student student, StudentRequest request) {
        student.setFullName(request.fullName().trim());
        student.setDob(request.dob());
        student.setSchool(schoolRepository.findById(request.schoolId().trim())
                .orElseThrow(() -> new AppException(ErrorCode.SCHOOL_NOT_FOUND)));
        student.setSchoolGrade(Texts.trimToNull(request.schoolGrade()));
        String levelId = Texts.trimToNull(request.levelId());
        student.setLevel(levelId == null ? null
                : levelRepository.findById(levelId).orElseThrow(() -> new AppException(ErrorCode.LEVEL_NOT_FOUND)));
        student.setParentName(Texts.trimToNull(request.parentName()));
        student.setParentPhone(Texts.trimToNull(request.parentPhone()));
        student.setNote(Texts.trimToNull(request.note()));
    }

    /** HS00001, HS00002, ... one more than the highest code so far. */
    private String nextCode() {
        String max = studentRepository.findMaxCode();
        int next = 1;
        if (max != null && max.startsWith(CODE_PREFIX)) {
            try {
                next = Integer.parseInt(max.substring(CODE_PREFIX.length())) + 1;
            } catch (NumberFormatException e) {
                next = (int) studentRepository.count() + 1;
            }
        }
        return CODE_PREFIX + String.format("%05d", next);
    }

    Student findStudent(String id) {
        return studentRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_FOUND));
    }
}
