package com.devteria.identity_service.entity;

import com.devteria.identity_service.enums.HomeworkStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.Instant;

/** GV-07: what the teacher marked for one student. No row means not marked yet. */
@Entity
@Table(name = "homework_results",
        uniqueConstraints = @UniqueConstraint(name = "uk_homework_result", columnNames = {"homework_id", "student_id"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class HomeworkResult {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "homework_id", nullable = false)
    Homework homework;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    Student student;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    HomeworkStatus status;

    /** Out of 10, one decimal; optional. */
    @Column(precision = 5, scale = 1)
    BigDecimal score;

    @Column(length = 1000)
    String comment;

    /** When the family was told it wasn't done after the due date (PH-11); at most once. */
    Instant alertedAt;

    @Column(nullable = false)
    Instant markedAt;
}
