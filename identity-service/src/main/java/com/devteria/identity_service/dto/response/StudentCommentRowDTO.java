package com.devteria.identity_service.dto.response;

import java.time.Instant;

/** One student's line on a comment sheet (a session's quick comments, or a class's monthly comments). */
public record StudentCommentRowDTO(String studentId, String code, String fullName, String commentId, String content,
                                   String teacherName, Instant updatedAt) {
}
