package com.devteria.identity_service.entity;

import com.devteria.identity_service.enums.AnnouncementAudience;
import com.devteria.identity_service.enums.AnnouncementScope;
import com.devteria.identity_service.enums.AnnouncementStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

/**
 * AD-11 / GV-09: an announcement from the Admin or a teacher. Its recipients are fixed when it is sent
 * (AnnouncementRecipient), so the read rate is exact even if classes change later.
 */
@Entity
@Table(name = "announcements", indexes = @Index(name = "idx_announcements_status", columnList = "status, scheduledAt"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Announcement {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @Column(nullable = false, length = 200)
    String title;

    @Lob
    @Column(nullable = false)
    String content;

    /** A link (no uploads), like homework attachments. */
    @Column(length = 1000)
    String attachment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    AnnouncementScope scope;

    /** The class id (CLASS) or subject id (SUBJECT). */
    String scopeRef;

    /** For ALL: families, teachers or both. */
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    AnnouncementAudience audience;

    boolean requireAck;

    /** Null: send at once. */
    Instant scheduledAt;

    Instant sentAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    AnnouncementStatus status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    User sender;

    int recipientCount;

    @Column(nullable = false)
    Instant createdAt;
}
