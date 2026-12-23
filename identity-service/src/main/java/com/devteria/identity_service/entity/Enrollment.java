package com.devteria.identity_service.entity;

import com.devteria.identity_service.enums.DiscountReason;
import com.devteria.identity_service.enums.EnrollmentStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;

/**
 * AD-08: a student in a class. A transfer closes this row (LEFT, leftAt) and creates a new one,
 * so the history stays.
 */
@Entity
@Table(name = "enrollments", indexes = {
        @Index(name = "idx_enrollments_status", columnList = "status")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Enrollment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    Student student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "class_id", nullable = false)
    Clazz clazz;

    @Column(nullable = false)
    LocalDate joinedAt;

    LocalDate leftAt;

    /** The day a hold (bảo lưu) started; cleared on resume. From then on the student leaves attendance lists. */
    LocalDate heldAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    EnrollmentStatus status;

    /** Discount on the fee, 0..100. Used in phase 4. */
    int discountPercent;

    /** Why the discount was given (AD-10). */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    DiscountReason discountReason;

    /**
     * The first day fees are charged: the join day, or the day a trial became ACTIVE. Null while still on trial
     * (or if the trial ended without joining): a trial is never charged (BR-11).
     */
    LocalDate billableFrom;

    /** The enrollment this one was transferred from, if any. */
    String transferredFromId;

    /** Optimistic lock: saving an outdated copy fails with error 1104 instead of overwriting newer data. */
    @Version
    long version;

    @CreationTimestamp
    @Column(updatable = false)
    Instant createdAt;

    /** TRIAL and ACTIVE take a seat and count for time clashes (BR-03); ON_HOLD frees the seat. */
    public boolean takesSeat() {
        return status == EnrollmentStatus.TRIAL || status == EnrollmentStatus.ACTIVE;
    }
}
