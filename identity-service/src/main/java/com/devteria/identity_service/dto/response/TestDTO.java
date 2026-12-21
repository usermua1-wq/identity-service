package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.ClassTest;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record TestDTO(String id, String classId, String className, String name, LocalDate date, BigDecimal maxScore,
                      boolean published, Instant publishedAt, String teacherName, long scoredCount) {
    public static TestDTO of(ClassTest t, long scoredCount) {
        return new TestDTO(t.getId(), t.getClazz().getId(), t.getClazz().getName(), t.getName(), t.getDate(),
                t.getMaxScore(), t.isPublished(), t.getPublishedAt(), TeacherBriefDTO.of(t.getTeacher()).fullName(),
                scoredCount);
    }
}
