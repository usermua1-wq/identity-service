package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.response.ClassDTO;
import com.devteria.identity_service.dto.response.ClassStudentDTO;
import com.devteria.identity_service.dto.response.TeacherDTO;
import com.devteria.identity_service.entity.Clazz;
import com.devteria.identity_service.entity.Teacher;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.ClassStatus;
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
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/** GV-02/03: what a teacher sees. Only the teacher's own classes and the students in them, never fees. */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('TEACHER')")
public class TeacherPortalService {
    TeacherRepository teacherRepository;
    ClassRepository classRepository;
    EnrollmentRepository enrollmentRepository;
    CurrentUserProvider currentUserProvider;
    DataScopeService dataScopeService;
    Clock clock;

    @Transactional(readOnly = true)
    public TeacherDTO getMyProfile() {
        return TeacherDTO.of(currentTeacher());
    }

    /** The teacher's classes; without a status filter, all of them except closed ones. */
    @Transactional(readOnly = true)
    public List<ClassDTO> getMyClasses(ClassStatus status) {
        User user = currentUserProvider.getCurrentUser();
        LocalDate today = LocalDate.now(clock);
        Specification<Clazz> mine = (root, query, cb) -> cb.equal(root.get("teacher").get("user").get("id"), user.getId());
        return classRepository.findAll(mine, Sort.by("startDate")).stream()
                .filter(c -> status == null ? !c.isClosed() : c.statusOn(today) == status)
                .map(c -> ClassDTO.of(c, enrollmentRepository.countByClazzIdAndStatusIn(c.getId(), ScheduleRules.SEATED),
                        today))
                .toList();
    }

    @Transactional(readOnly = true)
    public ClassDTO getMyClass(String classId) {
        dataScopeService.checkClassAccess(classId);
        Clazz clazz = classRepository.findById(classId).orElseThrow(() -> new AppException(ErrorCode.CLASS_NOT_FOUND));
        return ClassDTO.of(clazz, enrollmentRepository.countByClazzIdAndStatusIn(classId, ScheduleRules.SEATED),
                LocalDate.now(clock));
    }

    /** GV-03: students currently in the class (trial, active, on hold). */
    @Transactional(readOnly = true)
    public List<ClassStudentDTO> getClassStudents(String classId) {
        dataScopeService.checkClassAccess(classId);
        return enrollmentRepository.findByClassId(classId, ScheduleRules.CURRENT).stream()
                .map(ClassStudentDTO::of)
                .toList();
    }

    private Teacher currentTeacher() {
        return teacherRepository.findByUserId(currentUserProvider.getCurrentUser().getId())
                .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
    }
}
