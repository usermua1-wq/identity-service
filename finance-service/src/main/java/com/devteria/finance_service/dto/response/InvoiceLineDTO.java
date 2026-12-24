package com.devteria.finance_service.dto.response;

import com.devteria.finance_service.entity.InvoiceLine;
import com.devteria.finance_service.enums.FeeType;
import com.devteria.finance_service.enums.InvoiceLineKind;
import com.devteria.finance_service.identity.IdentityData.Directory;

public record InvoiceLineDTO(String id, InvoiceLineKind kind, String classId, String className, String period,
                             String description, FeeType feeType, int billableSessions, int plannedSessions,
                             long unitPrice, int discountPercent, long amount, long discount, long net, String reason) {
    public static InvoiceLineDTO of(InvoiceLine l, Directory names) {
        return new InvoiceLineDTO(l.getId(), l.getKind(), l.getClassId(),
                names.className(l.getClassId()), l.getPeriod(), l.getDescription(), l.getFeeType(),
                l.getBillableSessions(), l.getPlannedSessions(), l.getUnitPrice(), l.getDiscountPercent(),
                l.getAmount(), l.getDiscount(), l.net(), l.getReason());
    }
}
