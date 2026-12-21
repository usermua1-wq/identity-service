package com.devteria.identity_service.entity;

import com.devteria.identity_service.enums.ClassStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * AD-05: a class (lớp học thêm). Named Clazz because Class is taken by java.lang.
 * Only CLOSED is stored; UPCOMING and ACTIVE follow from the start date (see {@link #statusOn}).
 */
@Entity
@Table(name = "classes")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Clazz {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @Column(nullable = false)
    String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    Subject subject;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "level_id", nullable = false)
    Level level;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false)
    Teacher teacher;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    Room room;

    @Column(nullable = false)
    LocalDate startDate;

    @Column(nullable = false)
    LocalDate endDate;

    @Column(nullable = false)
    int maxStudents;

    boolean closed;

    Instant closedAt;

    @OneToMany(mappedBy = "clazz", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("weekday ASC, startTime ASC")
    @Builder.Default
    List<ClassSchedule> schedules = new ArrayList<>();

    @CreationTimestamp
    @Column(updatable = false)
    Instant createdAt;

    public ClassStatus statusOn(LocalDate today) {
        if (closed) {
            return ClassStatus.CLOSED;
        }
        return today.isBefore(startDate) ? ClassStatus.UPCOMING : ClassStatus.ACTIVE;
    }
}
