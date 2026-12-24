package com.devteria.finance_service.entity;

import com.devteria.finance_service.enums.FeeType;
import com.devteria.finance_service.enums.InvoiceLineKind;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * One line of an invoice. CHARGE and ADJUSTMENT lines belong to an enrollment and a month (period); amount and
 * discount are signed whole đồng (an adjustment can be negative). MANUAL lines carry the Admin's reason.
 */
@Entity
@Table(name = "invoice_lines", indexes = {
        @Index(name = "idx_invoice_lines_enrollment", columnList = "enrollmentId"),
        @Index(name = "idx_invoice_lines_class", columnList = "classId")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class InvoiceLine {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    Invoice invoice;

    /** The enrollment this line charges and its class, in the identity service; both null on MANUAL lines. */
    String enrollmentId;

    String classId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    InvoiceLineKind kind;

    /** The month this line charges for ("yyyy-MM"); for MANUAL lines, the invoice's month. */
    @Column(nullable = false, length = 7)
    String period;

    @Column(nullable = false, length = 300)
    String description;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    FeeType feeType;

    /** Sessions charged (for an adjustment, the change in sessions). */
    int billableSessions;

    /** For MONTHLY, the sessions the month has by the weekly schedule. */
    int plannedSessions;

    long unitPrice;

    int discountPercent;

    long amount;

    long discount;

    @Column(length = 500)
    String reason;

    String createdBy;

    int sortOrder;

    public long net() {
        return amount - discount;
    }
}
