package com.devteria.identity_service.entity;

import com.devteria.identity_service.enums.AttendanceStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

/** GV-04: one row per student per session. */
@Entity
@Table(name = "attendances",
        uniqueConstraints = @UniqueConstraint(name = "uk_attendance", columnNames = {"session_id", "student_id"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Attendance {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    Session session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    Student student;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    AttendanceStatus status;

    @Column(length = 500)
    String note;

    /** User id of who marked it last. */
    @Column(nullable = false)
    String markedBy;

    @Column(nullable = false)
    Instant markedAt;
}
