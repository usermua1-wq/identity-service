package com.devteria.identity_service.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AuditLogDTO {
    Long id;
    String userId;
    /** The actor's username, looked up for display; null for system actions. */
    String username;
    String action;
    String tableName;
    String recordId;
    /** JSON text. */
    String oldValue;
    /** JSON text. */
    String newValue;
    String ip;
    Instant createdAt;
}
