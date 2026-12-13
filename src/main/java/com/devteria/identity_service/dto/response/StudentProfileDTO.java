package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Student;
import com.devteria.identity_service.enums.StudentStatus;

import java.time.LocalDate;

/** A student's profile for the family (PH-01): leaves out the Admin's internal note. */
public record StudentProfileDTO(String id, String code, String fullName, LocalDate dob, String school,
                                String schoolGrade, String parentName, String parentPhone, StudentStatus status) {
    public static StudentProfileDTO of(Student s) {
        return new StudentProfileDTO(s.getId(), s.getCode(), s.getFullName(), s.getDob(), s.schoolName(),
                s.getSchoolGrade(), s.getParentName(), s.getParentPhone(), s.getStatus());
    }
}
