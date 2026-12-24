package com.devteria.finance_service.outbox;

import com.devteria.finance_service.identity.IdentityData;
import com.devteria.finance_service.security.CurrentUser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;

/**
 * Audit rows and alerts belong to the identity service. They are saved here in the same transaction as the change
 * they are about, then delivered (OutboxSender): so money never changes without its trace (BR-13), nothing is sent for
 * a change that was rolled back, and an identity service that is down only delays them.
 */
@Component
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class Outbox {
    public static final String FEE_PLANS_TABLE = "fee_plans";
    public static final String INVOICES_TABLE = "invoices";
    public static final String PAYMENTS_TABLE = "payments";

    /** The identity service's AuditAction names used here. */
    public enum Action {CREATE, UPDATE, DELETE, ISSUE, VOID, REMIND}

    /** The identity service's NotificationType names used here. */
    public enum Alert {INVOICE_ISSUED, PAYMENT_REMINDER, PAYMENT_DUE_SOON}

    /** Published when something was added. */
    record Added() {
    }

    private final OutboxRepository repository;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    /** A change by the caller (or by a job). oldValue is null for a create, newValue for a delete. */
    public void audit(Action action, String tableName, String recordId, Object oldValue, Object newValue) {
        CurrentUser user = CurrentUser.find().orElse(null);
        add(new IdentityData.Audit(user == null ? null : user.id(), user == null ? null : user.ip(), action.name(),
                tableName, recordId, json(oldValue), json(newValue), clock.instant()), null);
    }

    public void notifyFamilies(String studentId, Alert type, String title, String message, String invoiceId) {
        add(null, new IdentityData.Notice(studentId, type.name(), title, message, invoiceId));
    }

    private void add(IdentityData.Audit audit, IdentityData.Notice notice) {
        repository.save(OutboxEvent.builder()
                .payload(json(new IdentityData.Event(UUID.randomUUID().toString(), audit, notice)))
                .createdAt(clock.instant())
                .build());
        events.publishEvent(new Added());
    }

    private String json(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Can't write the event as JSON", e);
        }
    }
}
