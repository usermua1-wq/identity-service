package com.devteria.finance_service.outbox;

import com.devteria.finance_service.identity.IdentityClient;
import com.devteria.finance_service.identity.IdentityData;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Delivers the outbox right after each commit, and again every app.outbox.retry-every for whatever is left. An event
 * may be sent twice (the answer got lost); the identity service ignores the second one by its id.
 */
@Slf4j
@Component
public class OutboxSender {
    private final OutboxRepository repository;
    private final IdentityClient identity;
    private final ObjectMapper objectMapper;
    private final boolean automatic;
    private final AtomicBoolean queued = new AtomicBoolean();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "outbox-sender");
        t.setDaemon(true);
        return t;
    });

    /** automatic: off in tests, which call deliver() themselves. */
    public OutboxSender(OutboxRepository repository, IdentityClient identity, ObjectMapper objectMapper,
                        @Value("${app.outbox.automatic:true}") boolean automatic) {
        this.repository = repository;
        this.identity = identity;
        this.objectMapper = objectMapper;
        this.automatic = automatic;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void afterCommit(Outbox.Added added) {
        if (automatic && queued.compareAndSet(false, true)) { // one run delivers all that a transaction added
            executor.execute(() -> {
                queued.set(false);
                deliver();
            });
        }
    }

    @Scheduled(fixedDelayString = "${app.outbox.retry-every:PT15S}")
    void retry() {
        if (automatic) {
            deliver();
        }
    }

    /** Sends everything waiting, oldest first. */
    public synchronized void deliver() {
        try {
            long after = 0;
            List<OutboxEvent> batch;
            while (!(batch = repository.findTop100ByIdGreaterThanOrderById(after)).isEmpty()) {
                if (!send(batch)) {
                    return;
                }
                after = batch.get(batch.size() - 1).getId();
            }
        } catch (RuntimeException e) {
            log.error("Delivering the outbox failed; trying again later", e);
        }
    }

    /** False when it makes no sense to go on now. */
    private boolean send(List<OutboxEvent> batch) {
        try {
            identity.send(batch.stream().map(this::read).toList());
            repository.deleteAllInBatch(batch);
            return true;
        } catch (RestClientResponseException refused) {
            // One bad event must not hold up the others: find it by sending them one at a time.
            return batch.size() == 1 ? markRefused(batch.get(0), refused) : oneByOne(batch);
        } catch (RestClientException down) {
            log.warn("The identity service is unreachable; {}+ audit rows and alerts are waiting: {}", batch.size(),
                    down.getMessage());
            return false;
        }
    }

    private boolean oneByOne(List<OutboxEvent> batch) {
        boolean any = false;
        for (OutboxEvent event : batch) {
            any |= send(List.of(event));
        }
        return any;
    }

    /** It stays in the table and is tried again with the rest. */
    private boolean markRefused(OutboxEvent event, RestClientResponseException e) {
        event.setAttempts(event.getAttempts() + 1);
        String error = String.valueOf(e.getMessage());
        event.setLastError(error.substring(0, Math.min(error.length(), 500)));
        repository.save(event);
        log.error("The identity service refused outbox event {} ({} times): {}", event.getId(), event.getAttempts(), error);
        return false;
    }

    private IdentityData.Event read(OutboxEvent event) {
        try {
            return objectMapper.readValue(event.getPayload(), IdentityData.Event.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Outbox event " + event.getId() + " can't be read", e);
        }
    }

    @PreDestroy
    void stop() {
        executor.shutdown();
    }
}
