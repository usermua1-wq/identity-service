package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.TestScore;

import java.math.BigDecimal;
import java.time.LocalDate;

/** PH-07: one of a student's test scores; families only ever get published ones (BR-09). */
public record StudentScoreDTO(String testId, String classId, String className, String testName, LocalDate date,
                              BigDecimal maxScore, BigDecimal score, boolean published) {
    public static StudentScoreDTO of(TestScore s) {
        return new StudentScoreDTO(s.getTest().getId(), s.getTest().getClazz().getId(),
                s.getTest().getClazz().getName(), s.getTest().getName(), s.getTest().getDate(),
                s.getTest().getMaxScore(), s.getScore(), s.getTest().isPublished());
    }
}
