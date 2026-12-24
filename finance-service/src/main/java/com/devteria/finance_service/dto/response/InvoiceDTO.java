package com.devteria.finance_service.dto.response;

import com.devteria.finance_service.entity.Invoice;
import com.devteria.finance_service.enums.InvoiceStatus;
import com.devteria.finance_service.identity.IdentityData.Directory;
import com.devteria.finance_service.identity.IdentityData.Student;

import java.time.Instant;
import java.time.LocalDate;

/** locked: a newer invoice took over what was left here; pay that one instead. */
public record InvoiceDTO(String id, String code, String studentId, String studentCode, String studentName,
                         String period, long total, long discount, long previousDebt, long amountDue, long paidAmount,
                         long remaining, LocalDate dueDate, InvoiceStatus status, Instant issuedAt, boolean locked,
                         String voidReason) {
    public static InvoiceDTO of(Invoice i, Directory names) {
        Student student = names.student(i.getStudentId());
        return new InvoiceDTO(i.getId(), i.getCode(), i.getStudentId(), student.code(),
                student.fullName(), i.getPeriod(), i.getTotal(), i.getDiscount(), i.getPreviousDebt(),
                i.getAmountDue(), i.getPaidAmount(), i.remaining(), i.getDueDate(), i.getStatus(), i.getIssuedAt(),
                i.getCarriedToId() != null, i.getVoidReason());
    }
}
