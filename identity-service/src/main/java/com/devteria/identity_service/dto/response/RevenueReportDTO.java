package com.devteria.identity_service.dto.response;

import java.util.List;

/**
 * AD-12 for one month: billed (after discounts, on issued invoices, including later adjustments for that month),
 * by class; collected = payments received in the month; outstanding = everything still owed now.
 */
public record RevenueReportDTO(String month, long billed, long collected, long outstanding, List<ClassRow> classes) {
    public record ClassRow(String classId, String className, long billed) {
    }
}
