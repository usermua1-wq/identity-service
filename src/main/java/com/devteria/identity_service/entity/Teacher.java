package com.devteria.identity_service.entity;

import com.devteria.identity_service.enums.TeacherStatus;
import com.devteria.identity_service.enums.TeacherType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/**
 * AD-04: a teacher's profile. Name, phone and email live on the linked TEACHER account (User),
 * so the teacher's own edits through /me and the Admin's edits are the same data.
 */
@Entity
@Table(name = "teachers")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Teacher {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    User user;

    /** Subjects the teacher can teach. A class's subject must be one of them. */
    @ManyToMany
    @JoinTable(name = "teacher_subjects",
            joinColumns = @JoinColumn(name = "teacher_id"),
            inverseJoinColumns = @JoinColumn(name = "subject_id"))
    @Builder.Default
    Set<Subject> subjects = new HashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    TeacherType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    TeacherStatus status = TeacherStatus.ACTIVE;

    @CreationTimestamp
    @Column(updatable = false)
    Instant createdAt;
}
