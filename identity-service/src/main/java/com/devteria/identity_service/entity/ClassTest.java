package com.devteria.identity_service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** GV-08: a test in a class (the spec's "Test"; renamed to keep clear of test code). Families see it once published. */
@Entity
@Table(name = "class_tests", indexes = @Index(name = "idx_class_tests_class", columnList = "class_id"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ClassTest {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "class_id", nullable = false)
    Clazz clazz;

    @Column(nullable = false, length = 200)
    String name;

    @Column(nullable = false)
    LocalDate date;

    @Column(nullable = false, precision = 5, scale = 1)
    BigDecimal maxScore;

    boolean published;

    Instant publishedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false)
    Teacher teacher;

    @Column(nullable = false)
    Instant createdAt;
}
