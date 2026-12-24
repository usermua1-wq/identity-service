package com.devteria.finance_service.service;

import com.devteria.finance_service.entity.FeePlan;
import com.devteria.finance_service.entity.Invoice;
import com.devteria.finance_service.entity.InvoiceLine;
import com.devteria.finance_service.entity.Payment;
import com.devteria.finance_service.enums.FeeType;
import com.devteria.finance_service.enums.InvoiceLineKind;
import com.devteria.finance_service.enums.InvoiceStatus;
import com.devteria.finance_service.enums.PaymentMethod;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** What the audit log keeps of each record; the same fields as before the split, so old and new rows compare. */
public final class Snapshots {
    private Snapshots() {
    }

    public record FeePlanSnapshot(String id, String classId, FeeType type, long unitPrice, LocalDate effectiveFrom) {
        public static FeePlanSnapshot of(FeePlan p) {
            return new FeePlanSnapshot(p.getId(), p.getClassId(), p.getType(), p.getUnitPrice(), p.getEffectiveFrom());
        }
    }

    public record InvoiceLineSnapshot(InvoiceLineKind kind, String enrollmentId, String period, String description,
                                      int billableSessions, long unitPrice, long amount, long discount,
                                      String reason) {
        public static InvoiceLineSnapshot of(InvoiceLine l) {
            return new InvoiceLineSnapshot(l.getKind(), l.getEnrollmentId(), l.getPeriod(), l.getDescription(),
                    l.getBillableSessions(), l.getUnitPrice(), l.getAmount(), l.getDiscount(), l.getReason());
        }
    }

    public record InvoiceSnapshot(String id, String code, String studentId, String period, long total, long discount,
                                  long previousDebt, long amountDue, long paidAmount, LocalDate dueDate,
                                  InvoiceStatus status, String carriedToId, String voidReason,
                                  List<InvoiceLineSnapshot> lines) {
        public static InvoiceSnapshot of(Invoice i) {
            return new InvoiceSnapshot(i.getId(), i.getCode(), i.getStudentId(), i.getPeriod(), i.getTotal(),
                    i.getDiscount(), i.getPreviousDebt(), i.getAmountDue(), i.getPaidAmount(), i.getDueDate(),
                    i.getStatus(), i.getCarriedToId(), i.getVoidReason(),
                    i.getLines().stream().map(InvoiceLineSnapshot::of).toList());
        }
    }

    public record PaymentSnapshot(String id, String code, String invoiceId, long amount, PaymentMethod method,
                                  Instant paidAt, String receivedBy, String note) {
        public static PaymentSnapshot of(Payment p) {
            return new PaymentSnapshot(p.getId(), p.getCode(), p.getInvoice().getId(), p.getAmount(), p.getMethod(),
                    p.getPaidAt(), p.getReceivedBy(), p.getNote());
        }
    }
}
