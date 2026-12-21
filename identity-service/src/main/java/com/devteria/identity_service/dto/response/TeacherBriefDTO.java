package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Teacher;

/** A teacher as shown on a class: no contact details. */
public record TeacherBriefDTO(String id, String fullName) {
    public static TeacherBriefDTO of(Teacher teacher) {
        String name = teacher.getUser().getFullName();
        return new TeacherBriefDTO(teacher.getId(), name != null ? name : teacher.getUser().getUsername());
    }
}
