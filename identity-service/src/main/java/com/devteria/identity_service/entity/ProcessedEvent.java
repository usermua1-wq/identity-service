package com.devteria.identity_service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

/** An event of finance-service that was handled (BillingEventService), so that a second delivery does nothing. */
@Entity
@Table(name = "processed_events")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ProcessedEvent {
    @Id
    @Column(length = 40)
    String id;

    @Column(nullable = false)
    Instant processedAt;
}
