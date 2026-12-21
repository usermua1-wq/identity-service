package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.InvoiceLine;
import com.devteria.identity_service.enums.FeeType;
import com.devteria.identity_service.enums.InvoiceLineKind;

public record InvoiceLineDTO(String id, InvoiceLineKind kind, String classId, String className, String period,
                             String description, FeeType feeType, int billableSessions, int plannedSessions,
                             long unitPrice, int discountPercent, long amount, long discount, long net, String reason) {
    public static InvoiceLineDTO of(InvoiceLine l) {
        var clazz = l.getEnrollment() == null ? null : l.getEnrollment().getClazz();
        return new InvoiceLineDTO(l.getId(), l.getKind(), clazz == null ? null : clazz.getId(),
                clazz == null ? null : clazz.getName(), l.getPeriod(), l.getDescription(), l.getFeeType(),
                l.getBillableSessions(), l.getPlannedSessions(), l.getUnitPrice(), l.getDiscountPercent(),
                l.getAmount(), l.getDiscount(), l.net(), l.getReason());
    }
}
