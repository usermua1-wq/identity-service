package com.devteria.log_service.config;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings under {@code app.*}.
 *
 * @param ingestKey      shared secret other services send in {@code X-Ingest-Key}
 * @param ingestMaxBatch most queries accepted in one ingest call
 * @param identityMeUri  identity service's {@code GET /me}, used to check that a reader is ADMIN
 * @param identityTimeout how long to wait for that answer
 */
@ConfigurationProperties(prefix = "app")
public record AppLogProperties(
        String ingestKey,
        int ingestMaxBatch,
        String identityMeUri,
        Duration identityTimeout,
        Retention retention,
        Format format) {

    public AppLogProperties {
        if (ingestKey == null || ingestKey.isBlank()) {
            throw new IllegalStateException("app.ingest-key is not set: log-service's application.yaml was not loaded");
        }
        ingestMaxBatch = ingestMaxBatch <= 0 ? 1000 : ingestMaxBatch;
        identityTimeout = identityTimeout == null ? Duration.ofSeconds(5) : identityTimeout;
        retention = retention == null ? new Retention(3, null) : retention;
        format = format == null ? new Format(300, List.of()) : format;
    }

    /** Queries older than {@code days} are deleted by the job at {@code cron}. */
    public record Retention(int days, String cron) {
        public Retention {
            days = days <= 0 ? 3 : days; // a missing value must not mean "delete everything"
        }
    }

    /**
     * @param maxValueLength longer values are cut in the pretty SQL
     * @param maskedParams   parameter names whose values are replaced by *** before storing
     */
    public record Format(int maxValueLength, List<String> maskedParams) {
        public Format {
            maxValueLength = maxValueLength <= 0 ? 300 : maxValueLength;
            maskedParams = maskedParams == null ? List.of() : List.copyOf(maskedParams);
        }
    }
}
