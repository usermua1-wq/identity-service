package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.enums.HomeworkStatus;

import java.math.BigDecimal;

/** PH-07: a homework for one student with its mark; overdue: past due and not marked done. */
public record StudentHomeworkDTO(HomeworkDTO homework, HomeworkStatus status, BigDecimal score, String comment,
                                 boolean overdue) {
}
