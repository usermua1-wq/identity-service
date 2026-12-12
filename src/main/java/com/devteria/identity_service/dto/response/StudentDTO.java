package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Student;
import com.devteria.identity_service.enums.StudentStatus;

import java.time.Instant;
import java.time.LocalDate;

/** AD-07, for the Admin. */
public record StudentDTO(String id, String code, String fullName, LocalDate dob, String school, String schoolGrade,
                         String parentName, String parentPhone, String note, StudentStatus status,
                         Instant createdAt) {
    public static StudentDTO of(Student s) {
        return new StudentDTO(s.getId(), s.getCode(), s.getFullName(), s.getDob(), s.getSchool(), s.getSchoolGrade(),
                s.getParentName(), s.getParentPhone(), s.getNote(), s.getStatus(), s.getCreatedAt());
    }
}
