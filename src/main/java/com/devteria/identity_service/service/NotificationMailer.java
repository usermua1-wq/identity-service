package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppMailProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Optional email channel: after the transaction that created a notification commits, the same text goes by email,
 * off the request thread. A failed email is logged and never undoes anything.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationMailer {
    private final MailGateway mailGateway;
    private final AppMailProperties properties;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onCreated(NotificationService.Created event) {
        if (!properties.enabled()) {
            return;
        }
        try {
            mailGateway.send(event.email(), properties.subjectPrefix() + event.title(),
                    event.message() == null ? event.title() : event.message());
        } catch (RuntimeException e) {
            log.warn("Email to {} failed: {}", event.email(), e.getMessage());
        }
    }
}
