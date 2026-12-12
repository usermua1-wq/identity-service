package com.devteria.identity_service.dto.response;

import java.util.List;

/**
 * GV-06: comments for a session (sessionId set) or for a class's month (period set).
 * canEdit: the logged-in teacher may write here; templates: ready-made phrases.
 */
public record CommentSheetDTO(String sessionId, String classId, String className, String period, boolean canEdit,
                              List<String> templates, List<StudentCommentRowDTO> items) {
}
