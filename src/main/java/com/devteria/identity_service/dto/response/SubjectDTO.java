package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Subject;

public record SubjectDTO(String id, String name) {
    public static SubjectDTO of(Subject subject) {
        return new SubjectDTO(subject.getId(), subject.getName());
    }
}
