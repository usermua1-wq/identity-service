package com.devteria.identity_service.dto.response;

import java.util.List;

/**
 * Dashboard: active students by school grade. {@code grades} always lists grades 6 to 12 in order (count may be 0);
 * {@code other} counts students whose grade is empty or outside 6–12.
 */
public record GradeStatsDTO(long total, List<GradeCount> grades, long other) {
    public record GradeCount(int grade, long count) {
    }
}
