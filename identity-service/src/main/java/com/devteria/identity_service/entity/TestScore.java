package com.devteria.identity_service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.Instant;

/** GV-08: one student's score on a test, 0..maxScore with one decimal. */
@Entity
@Table(name = "test_scores",
        uniqueConstraints = @UniqueConstraint(name = "uk_test_score", columnNames = {"test_id", "student_id"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TestScore {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "test_id", nullable = false)
    ClassTest test;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    Student student;

    @Column(nullable = false, precision = 5, scale = 1)
    BigDecimal score;

    @Column(nullable = false)
    Instant updatedAt;
}
