package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Payment;
import com.devteria.identity_service.enums.PaymentMethod;

import java.time.Instant;

/** A payment, also used as the printable receipt (biên lai). */
public record PaymentDTO(String id, String code, String invoiceId, String invoiceCode, String period,
                         String studentCode, String studentName, long amount, PaymentMethod method, Instant paidAt,
                         String receivedByName, String note) {
    public static PaymentDTO of(Payment p, String receivedByName) {
        var invoice = p.getInvoice();
        return new PaymentDTO(p.getId(), p.getCode(), invoice.getId(), invoice.getCode(), invoice.getPeriod(),
                invoice.getStudent().getCode(), invoice.getStudent().getFullName(), p.getAmount(), p.getMethod(),
                p.getPaidAt(), receivedByName, p.getNote());
    }
}
