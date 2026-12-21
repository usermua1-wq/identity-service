package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Invoice;
import com.devteria.identity_service.enums.InvoiceStatus;

import java.time.Instant;
import java.time.LocalDate;

/** locked: a newer invoice took over what was left here; pay that one instead. */
public record InvoiceDTO(String id, String code, String studentId, String studentCode, String studentName,
                         String period, long total, long discount, long previousDebt, long amountDue, long paidAmount,
                         long remaining, LocalDate dueDate, InvoiceStatus status, Instant issuedAt, boolean locked,
                         String voidReason) {
    public static InvoiceDTO of(Invoice i) {
        return new InvoiceDTO(i.getId(), i.getCode(), i.getStudent().getId(), i.getStudent().getCode(),
                i.getStudent().getFullName(), i.getPeriod(), i.getTotal(), i.getDiscount(), i.getPreviousDebt(),
                i.getAmountDue(), i.getPaidAmount(), i.remaining(), i.getDueDate(), i.getStatus(), i.getIssuedAt(),
                i.getCarriedToId() != null, i.getVoidReason());
    }
}
