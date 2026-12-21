package com.devteria.identity_service.dto.response;

import java.util.List;

/**
 * Result of making the month's DRAFT invoices. skipped: students whose invoice was already issued.
 * classesWithoutPlan: classes with sessions to charge but no fee plan; their students got no line for them.
 */
public record InvoiceGenerationDTO(String period, int created, int updated, int skipped, int voided,
                                   List<String> classesWithoutPlan) {
}
