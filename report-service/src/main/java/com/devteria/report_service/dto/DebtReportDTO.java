package com.devteria.report_service.dto;

import java.time.LocalDate;
import java.util.List;

/** AD-10: students who still owe, by their newest invoice; total is what they owe together. */
public record DebtReportDTO(List<Item> items, long total, int count) {
    /** The invoice fields the report shows. */
    public record Item(String code, String studentCode, String studentName, String period, long amountDue,
                       long paidAmount, long remaining, LocalDate dueDate, String status) {
    }
}
