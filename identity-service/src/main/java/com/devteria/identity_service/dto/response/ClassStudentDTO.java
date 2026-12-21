package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Enrollment;
import com.devteria.identity_service.entity.Student;
import com.devteria.identity_service.enums.EnrollmentStatus;

import java.time.LocalDate;

/** GV-03: a student in the teacher's class. No fee or discount. */
public record ClassStudentDTO(String enrollmentId, String studentId, String code, String fullName, LocalDate dob,
                              String school, String schoolGrade, String parentName, String parentPhone,
                              EnrollmentStatus status, LocalDate joinedAt) {
    public static ClassStudentDTO of(Enrollment e) {
        Student s = e.getStudent();
        return new ClassStudentDTO(e.getId(), s.getId(), s.getCode(), s.getFullName(), s.getDob(), s.schoolName(),
                s.getSchoolGrade(), s.getParentName(), s.getParentPhone(), e.getStatus(), e.getJoinedAt());
    }
}
