package com.devteria.identity_service.entity;

import com.devteria.identity_service.enums.NotificationType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

/** An in-web alert for one account (PH-11, BR-08; makeup schedules for AD-09). No SMS or Zalo. */
@Entity
@Table(name = "notifications", indexes = @Index(name = "idx_notifications_user", columnList = "userId"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false)
    String userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    NotificationType type;

    @Column(nullable = false)
    String title;

    @Column(length = 1000)
    String message;

    String studentId;

    String sessionId;

    String invoiceId;

    /** Phase 6: the announcement this notification delivers. */
    String announcementId;

    @Column(nullable = false)
    Instant createdAt;

    Instant readAt;
}
