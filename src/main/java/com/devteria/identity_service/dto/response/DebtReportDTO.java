package com.devteria.identity_service.dto.response;

import java.util.List;

/** AD-10: students who still owe, by their newest invoice; total is what they owe together. */
public record DebtReportDTO(List<InvoiceDTO> items, long total, int count) {
}
