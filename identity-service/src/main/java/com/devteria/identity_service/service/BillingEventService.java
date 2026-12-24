package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.internal.BillingData;
import com.devteria.identity_service.entity.ProcessedEvent;
import com.devteria.identity_service.repository.ProcessedEventRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

/**
 * Audit rows and alerts from finance-service, which sends each at least once (its Outbox). All of a call is handled or
 * none of it; an event that was handled before is skipped.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('SERVICE')")
public class BillingEventService {
    ProcessedEventRepository processedEventRepository;
    AuditService auditService;
    NotificationService notificationService;
    Clock clock;

    /** Returns how many were new. */
    @Transactional
    public int apply(List<BillingData.Event> events) {
        int applied = 0;
        for (BillingData.Event event : events) {
            if (processedEventRepository.existsById(event.id())) {
                continue;
            }
            processedEventRepository.save(new ProcessedEvent(event.id(), clock.instant()));
            if (event.audit() != null) {
                auditService.recordFor(event.audit());
            }
            if (event.notice() != null) {
                BillingData.Notice n = event.notice();
                notificationService.notifyFamilies(n.studentId(), n.type(), n.title(), n.message(), null, n.invoiceId());
            }
            applied++;
        }
        return applied;
    }
}
