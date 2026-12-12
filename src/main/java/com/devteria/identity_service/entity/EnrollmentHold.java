package com.devteria.identity_service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;

/** One hold (bảo lưu) of an enrollment, [fromDate, toDate); toDate is null while it lasts. Fees stop meanwhile (BR-12). */
@Entity
@Table(name = "enrollment_holds", indexes = @Index(name = "idx_enrollment_holds_enrollment", columnList = "enrollment_id"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EnrollmentHold {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enrollment_id", nullable = false)
    Enrollment enrollment;

    @Column(nullable = false)
    LocalDate fromDate;

    LocalDate toDate;

    public boolean covers(LocalDate date) {
        return !date.isBefore(fromDate) && (toDate == null || date.isBefore(toDate));
    }
}
