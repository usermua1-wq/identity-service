package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.enums.HomeworkStatus;

import java.math.BigDecimal;
import java.util.List;

/** GV-07: a homework and each student's mark (status null: not marked yet). */
public record HomeworkDetailDTO(HomeworkDTO homework, boolean canEdit, List<Row> items) {
    public record Row(String studentId, String code, String fullName, HomeworkStatus status, BigDecimal score,
                      String comment) {
    }
}
