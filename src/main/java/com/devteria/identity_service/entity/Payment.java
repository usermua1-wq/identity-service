package com.devteria.identity_service.entity;

import com.devteria.identity_service.enums.PaymentMethod;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

/** AD-10: money received for an invoice; an invoice can be paid in several payments. code is the receipt number. */
@Entity
@Table(name = "payments", indexes = {
        @Index(name = "idx_payments_invoice", columnList = "invoice_id"),
        @Index(name = "idx_payments_paid_at", columnList = "paidAt")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @Column(nullable = false, unique = true, length = 20)
    String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    Invoice invoice;

    @Column(nullable = false)
    long amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    PaymentMethod method;

    @Column(nullable = false)
    Instant paidAt;

    /** User id of the Admin who received it. */
    @Column(nullable = false)
    String receivedBy;

    @Column(length = 500)
    String note;
}
