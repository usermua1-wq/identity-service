package com.devteria.identity_service.entity;

import com.devteria.identity_service.enums.CommentType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

/**
 * GV-06: a teacher's comment on a student. SESSION comments belong to one session (one per student and session);
 * MONTHLY comments to a class and a month "yyyy-MM" (one per student, class and month). The class is stored for
 * both, so a student in two classes gets a monthly comment from each teacher.
 */
@Entity
@Table(name = "comments", uniqueConstraints = {
        @UniqueConstraint(name = "uk_comment_session", columnNames = {"session_id", "student_id"}),
        @UniqueConstraint(name = "uk_comment_monthly", columnNames = {"class_id", "student_id", "period"})},
        indexes = @Index(name = "idx_comments_student", columnList = "student_id"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Comment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "class_id", nullable = false)
    Clazz clazz;

    /** Null for MONTHLY comments. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id")
    Session session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    Student student;

    /** Who wrote it (a substitute for their session). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false)
    Teacher teacher;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    CommentType type;

    /** "yyyy-MM" for MONTHLY comments; null for SESSION comments. */
    @Column(length = 7)
    String period;

    @Column(nullable = false, length = 2000)
    String content;

    @Column(nullable = false)
    Instant createdAt;

    Instant updatedAt;
}
