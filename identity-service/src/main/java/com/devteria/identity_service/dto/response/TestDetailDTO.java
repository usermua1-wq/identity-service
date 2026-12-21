package com.devteria.identity_service.dto.response;

import java.math.BigDecimal;
import java.util.List;

/** GV-08: a test and each student's score (null: none entered). */
public record TestDetailDTO(TestDTO test, boolean canEdit, List<Row> items) {
    public record Row(String studentId, String code, String fullName, BigDecimal score) {
    }
}
