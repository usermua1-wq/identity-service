package com.devteria.log_service.config;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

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
        Storage storage,
        Retention retention,
        Format format) {

    public AppLogProperties {
        if (ingestKey == null || ingestKey.isBlank()) {
            throw new IllegalStateException("app.ingest-key is not set: log-service's application.yaml was not loaded");
        }
        ingestMaxBatch = ingestMaxBatch <= 0 ? 1000 : ingestMaxBatch;
        identityTimeout = identityTimeout == null ? Duration.ofSeconds(5) : identityTimeout;
        storage = storage == null ? new Storage(null, null, null) : storage;
        retention = retention == null ? new Retention(3, null) : retention;
        format = format == null ? new Format(300, List.of()) : format;
    }

    /**
     * Text files the log is kept in.
     *
     * @param directory    folder; a relative one is inside log-service/
     * @param maxFileSize  a fuller file is followed by a new one
     * @param maxTotalSize all files together; the oldest are deleted beyond it
     */
    public record Storage(String directory, DataSize maxFileSize, DataSize maxTotalSize) {
        public Storage {
            directory = directory == null || directory.isBlank() ? "logs" : directory;
            maxFileSize = positive(maxFileSize, 10);
            maxTotalSize = positive(maxTotalSize, 200);
        }

        private static DataSize positive(DataSize size, long defaultMegabytes) {
            return size == null || size.toBytes() <= 0 ? DataSize.ofMegabytes(defaultMegabytes) : size;
        }
    }

    /** Files last written more than {@code days} ago are deleted by the job at {@code cron}. */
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
