package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Homework;

import java.time.Instant;
import java.time.LocalDate;

public record HomeworkDTO(String id, String classId, String className, String sessionId, LocalDate sessionDate,
                          String title, String description, String attachment, LocalDate assignedOn,
                          LocalDate dueDate, String teacherName, long markedCount, Instant createdAt) {
    public static HomeworkDTO of(Homework h, long markedCount) {
        return new HomeworkDTO(h.getId(), h.getClazz().getId(), h.getClazz().getName(),
                h.getSession() == null ? null : h.getSession().getId(),
                h.getSession() == null ? null : h.getSession().getDate(), h.getTitle(), h.getDescription(),
                h.getAttachment(), h.getAssignedOn(), h.getDueDate(), TeacherBriefDTO.of(h.getTeacher()).fullName(),
                markedCount, h.getCreatedAt());
    }
}
