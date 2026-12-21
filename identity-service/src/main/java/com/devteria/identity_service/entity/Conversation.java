package com.devteria.identity_service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

/** GV-10 / PH-10: one conversation between a family account and a teacher or Admin account (BR-15). */
@Entity
@Table(name = "conversations",
        uniqueConstraints = @UniqueConstraint(name = "uk_conversation_pair", columnNames = {"family_id", "staff_id"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Conversation {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "family_id", nullable = false)
    User family;

    /** A TEACHER or an ADMIN account. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "staff_id", nullable = false)
    User staff;

    @Column(nullable = false)
    Instant createdAt;

    /** For ordering the list; null until the first message. */
    Instant lastMessageAt;

    public boolean hasMember(String userId) {
        return family.getId().equals(userId) || staff.getId().equals(userId);
    }

    public User other(String userId) {
        return family.getId().equals(userId) ? staff : family;
    }
}
