package com.devteria.finance_service.dto.response;

import com.devteria.finance_service.entity.Payment;
import com.devteria.finance_service.enums.PaymentMethod;
import com.devteria.finance_service.identity.IdentityData.Directory;
import com.devteria.finance_service.identity.IdentityData.Student;

import java.time.Instant;

/** A payment, also used as the printable receipt (biên lai). */
public record PaymentDTO(String id, String code, String invoiceId, String invoiceCode, String period,
                         String studentCode, String studentName, long amount, PaymentMethod method, Instant paidAt,
                         String receivedByName, String note) {
    public static PaymentDTO of(Payment p, String receivedByName, Directory names) {
        var invoice = p.getInvoice();
        Student student = names.student(invoice.getStudentId());
        return new PaymentDTO(p.getId(), p.getCode(), invoice.getId(), invoice.getCode(), invoice.getPeriod(),
                student.code(), student.fullName(), p.getAmount(), p.getMethod(),
                p.getPaidAt(), receivedByName, p.getNote());
    }
}
