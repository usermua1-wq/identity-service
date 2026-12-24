package com.devteria.finance_service.entity;

import com.devteria.finance_service.enums.FeeType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;

/** AD-10: a class's fee from a date on. The newest plan already in effect applies. */
@Entity
@Table(name = "fee_plans", uniqueConstraints = @UniqueConstraint(name = "uk_fee_plans_class_from", columnNames = {"classId", "effectiveFrom"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class FeePlan {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    /** The class, in the identity service. */
    @Column(nullable = false)
    String classId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    FeeType type;

    /** In đồng: per month (MONTHLY) or per session (PER_SESSION). */
    @Column(nullable = false)
    long unitPrice;

    @Column(nullable = false)
    LocalDate effectiveFrom;

    @CreationTimestamp
    @Column(updatable = false)
    Instant createdAt;
}
