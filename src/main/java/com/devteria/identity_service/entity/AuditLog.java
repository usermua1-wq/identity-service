package com.devteria.identity_service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

/** One row per create / update / delete (AD-13). Old and new values are JSON snapshots. */
@Entity
@Table(name = "audit_log", indexes = {
        @Index(name = "idx_audit_log_created_at", columnList = "createdAt"),
        @Index(name = "idx_audit_log_user_id", columnList = "userId"),
        @Index(name = "idx_audit_log_table_name", columnList = "tableName")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    /** Who did it; null when the system did it, e.g. the lock after failed logins. */
    String userId;

    @Column(nullable = false, length = 40)
    String action;

    @Column(nullable = false, length = 64)
    String tableName;

    String recordId;

    @Lob
    String oldValue;

    @Lob
    String newValue;

    @Column(length = 64)
    String ip;

    @Column(nullable = false)
    Instant createdAt;
}
