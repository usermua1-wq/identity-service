package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Teacher;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.TeacherStatus;
import com.devteria.identity_service.enums.TeacherType;
import com.devteria.identity_service.enums.UserStatus;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/** AD-04. Name and contact come from the teacher's account. */
public record TeacherDTO(String id, String userId, String username, UserStatus accountStatus, String fullName,
                         String phone, String email, List<SubjectDTO> subjects, TeacherType type,
                         TeacherStatus status, Instant createdAt) {
    public static TeacherDTO of(Teacher teacher) {
        User user = teacher.getUser();
        return new TeacherDTO(teacher.getId(), user.getId(), user.getUsername(), user.getStatus(), user.getFullName(),
                user.getPhone(), user.getEmail(),
                teacher.getSubjects().stream().map(SubjectDTO::of).sorted(Comparator.comparing(SubjectDTO::name)).toList(),
                teacher.getType(), teacher.getStatus(), teacher.getCreatedAt());
    }
}
