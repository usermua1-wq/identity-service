package com.devteria.identity_service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;
import java.time.LocalDate;

/** GV-07: homework for a class, optionally given in one session. The attachment is a link (no uploads). */
@Entity
@Table(name = "homework", indexes = @Index(name = "idx_homework_class", columnList = "class_id"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Homework {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "class_id", nullable = false)
    Clazz clazz;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id")
    Session session;

    @Column(nullable = false, length = 200)
    String title;

    @Column(length = 2000)
    String description;

    /** A link to the material (Google Drive and so on). */
    @Column(length = 1000)
    String attachment;

    @Column(nullable = false)
    LocalDate dueDate;

    /** The day it was given; who it is for is decided by who was in the class that day. */
    @Column(nullable = false)
    LocalDate assignedOn;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false)
    Teacher teacher;

    @Column(nullable = false)
    Instant createdAt;
}
