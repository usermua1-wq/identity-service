package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.response.StudentClassDTO;
import com.devteria.identity_service.dto.response.StudentProfileDTO;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.AccountStudentRepository;
import com.devteria.identity_service.repository.EnrollmentRepository;
import com.devteria.identity_service.repository.StudentRepository;
import com.devteria.identity_service.security.CurrentUserProvider;
import com.devteria.identity_service.security.DataScopeService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/** PH-01/03: what a FAMILY account sees. Only the students linked to it. */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('FAMILY')")
public class FamilyPortalService {
    AccountStudentRepository accountStudentRepository;
    StudentRepository studentRepository;
    EnrollmentRepository enrollmentRepository;
    CurrentUserProvider currentUserProvider;
    DataScopeService dataScopeService;
    Clock clock;

    /** PH-01: the students to choose from. */
    @Transactional(readOnly = true)
    public List<StudentProfileDTO> getMyStudents() {
        String userId = currentUserProvider.getCurrentUser().getId();
        return accountStudentRepository.findByUserId(userId).stream()
                .map(link -> StudentProfileDTO.of(link.getStudent()))
                .toList();
    }

    @Transactional(readOnly = true)
    public StudentProfileDTO getStudent(String studentId) {
        dataScopeService.checkStudentAccess(studentId);
        return StudentProfileDTO.of(studentRepository.findById(studentId)
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_FOUND)));
    }

    /** PH-03: the classes the student is in now (trial, active, on hold). */
    @Transactional(readOnly = true)
    public List<StudentClassDTO> getStudentClasses(String studentId) {
        dataScopeService.checkStudentAccess(studentId);
        LocalDate today = LocalDate.now(clock);
        return enrollmentRepository.findByStudentId(studentId, ScheduleRules.CURRENT).stream()
                .map(e -> StudentClassDTO.of(e, today))
                .toList();
    }
}
