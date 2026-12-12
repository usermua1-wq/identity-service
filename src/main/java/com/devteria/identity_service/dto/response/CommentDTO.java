package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Comment;
import com.devteria.identity_service.enums.CommentType;

import java.time.Instant;
import java.time.LocalDate;

/** A comment as listed for a student (PH-07, Admin). sessionDate is set for SESSION comments. */
public record CommentDTO(String id, CommentType type, String classId, String className, String sessionId,
                         LocalDate sessionDate, String period, String studentId, String content, String teacherName,
                         Instant createdAt, Instant updatedAt) {
    public static CommentDTO of(Comment c) {
        return new CommentDTO(c.getId(), c.getType(), c.getClazz().getId(), c.getClazz().getName(),
                c.getSession() == null ? null : c.getSession().getId(),
                c.getSession() == null ? null : c.getSession().getDate(), c.getPeriod(), c.getStudent().getId(),
                c.getContent(), TeacherBriefDTO.of(c.getTeacher()).fullName(), c.getCreatedAt(), c.getUpdatedAt());
    }
}
