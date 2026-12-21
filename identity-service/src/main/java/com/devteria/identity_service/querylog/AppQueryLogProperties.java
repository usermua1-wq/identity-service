package com.devteria.identity_service.querylog;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Sending every SQL statement to the log service (app.query-log.* in application.yaml).
 *
 * @param enabled              off in tests; when off nothing is wrapped or sent
 * @param serviceName          the module name shown in the log service
 * @param endpoint             log service's ingest URL
 * @param ingestKey            shared secret, sent as X-Ingest-Key
 * @param queueCapacity        queries waiting to be sent; when full, new ones are dropped (and counted)
 * @param batchSize            queries per POST
 * @param flushInterval        how often the queue is sent
 * @param maxParamLength       longer bound values are cut before sending
 * @param maxQueriesPerRequest queries kept for one HTTP request; the rest are dropped
 */
@ConfigurationProperties(prefix = "app.query-log")
public record AppQueryLogProperties(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("identity-service") String serviceName,
        @DefaultValue("http://localhost:8090/log/internal/queries") String endpoint,
        @DefaultValue("dev-log-ingest-key") String ingestKey,
        @DefaultValue("20000") int queueCapacity,
        @DefaultValue("500") int batchSize,
        @DefaultValue("1s") Duration flushInterval,
        @DefaultValue("2000") int maxParamLength,
        @DefaultValue("2000") int maxQueriesPerRequest) {
}
