package com.devteria.identity_service.querylog;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * Sends the buffer to the log service in batches, on its own daemon thread (not the app's scheduler, so a slow
 * log service never delays a job). If the log service does not answer, the batch is dropped and counted: query
 * logs are for diagnosis and must never pile up in memory or block the app. A warning is written at most once a
 * minute.
 */
public class QueryLogShipper {
    private static final Logger log = LoggerFactory.getLogger(QueryLogShipper.class);
    static final String KEY_HEADER = "X-Ingest-Key";

    /** Where a batch goes; replaced in tests. */
    @FunctionalInterface
    public interface Sink {
        void send(List<RequestEvent> batch);
    }

    private final QueryLogBuffer buffer;
    private final AppQueryLogProperties properties;
    private final Sink sink;
    private final Clock clock;
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "query-log-shipper");
        t.setDaemon(true);
        return t;
    });
    private Instant lastWarning = Instant.EPOCH;

    public QueryLogShipper(QueryLogBuffer buffer, AppQueryLogProperties properties, Sink sink, Clock clock) {
        this.buffer = buffer;
        this.properties = properties;
        this.sink = sink;
        this.clock = clock;
    }

    public static Sink httpSink(RestClient.Builder builder, AppQueryLogProperties properties) {
        RestClient client = builder.build();
        return batch -> client.post()
                .uri(properties.endpoint())
                .header(KEY_HEADER, properties.ingestKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(batch)
                .retrieve()
                .toBodilessEntity();
    }

    public void start() {
        long every = Math.max(properties.flushInterval().toMillis(), 100);
        executor.scheduleWithFixedDelay(this::flush, every, every, TimeUnit.MILLISECONDS);
    }

    public void stop() {
        executor.shutdown();
        flush();
    }

    /** Sends everything waiting, batch by batch. */
    public synchronized void flush() {
        try {
            List<RequestEvent> batch;
            while (!(batch = buffer.drain(Math.max(properties.batchSize(), 1))).isEmpty()) {
                try {
                    sink.send(batch);
                } catch (RuntimeException e) {
                    buffer.addDropped(batch.size());
                    warn(e);
                    return; // try again next tick instead of hammering a service that is down
                }
            }
        } catch (RuntimeException e) {
            log.warn("Query log flush failed", e);
        }
    }

    private void warn(RuntimeException e) {
        Instant now = Instant.now(clock);
        if (Duration.between(lastWarning, now).compareTo(Duration.ofMinutes(1)) >= 0) {
            lastWarning = now;
            log.warn("Query log service unreachable at {} ({}); {} records dropped so far", properties.endpoint(),
                    e.getMessage(), buffer.dropped());
        }
    }
}
