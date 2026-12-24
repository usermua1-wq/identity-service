package com.devteria.finance_service.outbox;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

/** An event waiting to be delivered to the identity service; deleted once it is. */
@Entity
@Table(name = "outbox")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class OutboxEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    /** IdentityData.Event as JSON. */
    @Lob
    @Column(nullable = false, length = Integer.MAX_VALUE)
    String payload;

    @Column(nullable = false)
    Instant createdAt;

    /** Times the identity service refused it. */
    int attempts;

    @Column(length = 500)
    String lastError;
}
