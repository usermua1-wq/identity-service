package com.devteria.identity_service.entity;

import com.devteria.identity_service.enums.AbsenceStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

/** PH-06: a family reports a student will miss a session (BR-06). The Admin may give it a makeup (AD-09). */
@Entity
@Table(name = "absence_notices")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AbsenceNotice {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    Student student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    Session session;

    @Column(length = 500)
    String reason;

    /** User id of who reported it. */
    @Column(nullable = false)
    String createdBy;

    @Column(nullable = false)
    Instant createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "makeup_session_id")
    Session makeupSession;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    AbsenceStatus status;
}
