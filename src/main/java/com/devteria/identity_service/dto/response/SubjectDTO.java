package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Subject;
import com.devteria.identity_service.enums.SubjectGrade;

public record SubjectDTO(String id, String name, SubjectGrade grade) {
    public static SubjectDTO of(Subject subject) {
        return new SubjectDTO(subject.getId(), subject.getName(), subject.getGrade());
    }
}
