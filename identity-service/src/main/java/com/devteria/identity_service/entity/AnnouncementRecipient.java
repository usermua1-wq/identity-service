package com.devteria.identity_service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

/** The spec's AnnouncementRead: one row per recipient, written when the announcement is sent. */
@Entity
@Table(name = "announcement_recipients",
        uniqueConstraints = @UniqueConstraint(name = "uk_announcement_recipient", columnNames = {"announcement_id", "user_id"}),
        indexes = @Index(name = "idx_announcement_recipients_user", columnList = "user_id"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AnnouncementRecipient {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "announcement_id", nullable = false)
    Announcement announcement;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    User user;

    Instant readAt;

    /** Set when the announcement asks for it and the recipient confirmed; confirming also counts as reading. */
    Instant ackAt;
}
