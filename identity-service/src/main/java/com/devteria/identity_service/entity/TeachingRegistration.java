package com.devteria.identity_service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.SortNatural;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.TreeSet;
import java.util.SortedSet;

/**
 * A teacher's registered teaching time (added beyond the spec, 2026-12-18): one level, one subject, one time of day on
 * some weekdays (each weekday is one session a week), between two dates. The Admin opens a class from it; a class takes
 * its teacher, subject, level, dates and weekly schedule from here. One registration opens one class at most.
 */
@Entity
@Table(name = "teaching_registrations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TeachingRegistration {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false)
    Teacher teacher;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "level_id", nullable = false)
    Level level;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    Subject subject;

    @Column(nullable = false)
    LocalTime startTime;

    @Column(nullable = false)
    LocalTime endTime;

    /** Vietnamese numbering: 2 = Monday ... 8 = Sunday. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "teaching_registration_days", joinColumns = @JoinColumn(name = "registration_id"))
    @Column(name = "weekday", nullable = false)
    @SortNatural
    @Builder.Default
    SortedSet<Integer> weekdays = new TreeSet<>();

    @Column(nullable = false)
    LocalDate startDate;

    @Column(nullable = false)
    LocalDate endDate;

    /** The class opened from this registration, if any. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_id", unique = true)
    Clazz clazz;

    @CreationTimestamp
    @Column(updatable = false)
    Instant createdAt;
}
