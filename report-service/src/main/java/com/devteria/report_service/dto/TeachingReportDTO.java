package com.devteria.report_service.dto;

import java.util.List;

/** AD-12: sessions each teacher actually taught (DONE) in a month, the basis for pay. month is "yyyy-MM". */
public record TeachingReportDTO(String month, List<Row> teachers) {
    public record Row(String teacherId, String fullName, long doneSessions) {
    }
}
