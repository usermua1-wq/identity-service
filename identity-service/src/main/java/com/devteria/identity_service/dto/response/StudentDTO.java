package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Student;
import com.devteria.identity_service.enums.StudentStatus;

import java.time.Instant;
import java.time.LocalDate;

/** AD-07, for the Admin. school is the school's name, schoolId its catalog id. level is null when none is set. */
public record StudentDTO(String id, String code, String fullName, LocalDate dob, String schoolId, String school,
                         String schoolGrade, LevelDTO level, String parentName, String parentPhone, String note,
                         StudentStatus status, Instant createdAt) {
    public static StudentDTO of(Student s) {
        return new StudentDTO(s.getId(), s.getCode(), s.getFullName(), s.getDob(),
                s.getSchool() == null ? null : s.getSchool().getId(), s.schoolName(), s.getSchoolGrade(),
                s.getLevel() == null ? null : LevelDTO.of(s.getLevel()),
                s.getParentName(), s.getParentPhone(), s.getNote(), s.getStatus(), s.getCreatedAt());
    }
}
