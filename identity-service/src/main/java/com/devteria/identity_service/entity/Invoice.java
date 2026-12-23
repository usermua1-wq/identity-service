package com.devteria.identity_service.entity;

import com.devteria.identity_service.enums.InvoiceStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * AD-10: one invoice per student per month (period "yyyy-MM"), every class of the student as a line.
 * amountDue = total - discount + previousDebt. Amounts are whole đồng.
 * carriedToId: a newer invoice took over what was left to pay here; this one is then locked.
 */
@Entity
@Table(name = "invoices", indexes = {
        @Index(name = "idx_invoices_period", columnList = "period"),
        @Index(name = "idx_invoices_student", columnList = "student_id")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Invoice {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @Column(nullable = false, unique = true, length = 20)
    String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    Student student;

    @Column(nullable = false, length = 7)
    String period;

    /** Σ line amounts, before discounts. */
    long total;

    /** Σ line discounts. */
    long discount;

    /** What was left on the student's previous invoice (negative = credit). */
    long previousDebt;

    long amountDue;

    long paidAmount;

    LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    InvoiceStatus status;

    Instant issuedAt;

    String carriedToId;

    /** When the overdue reminder was last sent. */
    Instant remindedAt;

    /** When the family was told the due date is near (PH-11); at most once per invoice. */
    Instant dueSoonAt;

    @Column(length = 500)
    String voidReason;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    @Builder.Default
    List<InvoiceLine> lines = new ArrayList<>();

    /** Optimistic lock: saving an outdated copy fails with error 1104 instead of overwriting newer data. */
    @Version
    long version;

    @CreationTimestamp
    @Column(updatable = false)
    Instant createdAt;

    public long remaining() {
        return amountDue - paidAmount;
    }

    /** Recomputes the totals from the lines. */
    public void recalculate() {
        total = lines.stream().mapToLong(InvoiceLine::getAmount).sum();
        discount = lines.stream().mapToLong(InvoiceLine::getDiscount).sum();
        amountDue = total - discount + previousDebt;
    }
}
