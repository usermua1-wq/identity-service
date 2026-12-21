package com.devteria.identity_service.entity;

import com.devteria.identity_service.enums.SessionStatus;
import com.devteria.identity_service.enums.SessionType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

/**
 * AD-06: one meeting of a class. REGULAR sessions come from the class's weekly schedule; originDate and
 * originStartTime record the slot they came from, so generating again never duplicates a session, even one that
 * was moved. MAKEUP sessions are added by the Admin, for the whole class or only for students assigned to them.
 */
@Entity
@Table(name = "sessions",
        uniqueConstraints = @UniqueConstraint(name = "uk_session_origin",
                columnNames = {"class_id", "originDate", "originStartTime"}),
        indexes = @Index(name = "idx_sessions_date", columnList = "date"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Session {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "class_id", nullable = false)
    Clazz clazz;

    @Column(nullable = false)
    LocalDate date;

    @Column(nullable = false)
    LocalTime startTime;

    @Column(nullable = false)
    LocalTime endTime;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    Room room;

    /** Who actually teaches it: the class's teacher, or a substitute. Only this teacher marks attendance (BR-05). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false)
    Teacher teacher;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    SessionType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    SessionStatus status;

    /** For a MAKEUP session: true when the whole class attends, false when only assigned students do. */
    boolean wholeClass;

    /** What was taught, written when the session is closed (GV-05). */
    @Column(length = 2000)
    String content;

    /** Why it was cancelled or moved. */
    @Column(length = 500)
    String note;

    /** REGULAR only: the schedule slot this session was generated from. */
    LocalDate originDate;

    LocalTime originStartTime;

    @CreationTimestamp
    @Column(updatable = false)
    Instant createdAt;

    public boolean isMoved() {
        return originDate != null && (!originDate.equals(date) || !originStartTime.equals(startTime));
    }

    public Instant startsAt(ZoneId zone) {
        return LocalDateTime.of(date, startTime).atZone(zone).toInstant();
    }

    public Instant endsAt(ZoneId zone) {
        return LocalDateTime.of(date, endTime).atZone(zone).toInstant();
    }
}
