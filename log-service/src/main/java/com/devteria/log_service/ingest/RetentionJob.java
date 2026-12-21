package com.devteria.log_service.ingest;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.devteria.log_service.config.AppLogProperties;
import com.devteria.log_service.repository.QueryLogRepository;

/** Deletes queries older than {@code app.retention.days}; every query of every request adds up fast. */
@Component
public class RetentionJob {
    private static final Logger log = LoggerFactory.getLogger(RetentionJob.class);

    private final QueryLogRepository repository;
    private final AppLogProperties properties;
    private final Clock clock;

    public RetentionJob(QueryLogRepository repository, AppLogProperties properties, Clock clock) {
        this.repository = repository;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.retention.cron:0 30 3 * * *}")
    @Transactional
    public int purge() {
        Instant cutoff = Instant.now(clock).minus(Duration.ofDays(properties.retention().days()));
        int deleted = repository.deleteOlderThan(cutoff);
        if (deleted > 0) {
            log.info("Deleted {} query logs older than {}", deleted, cutoff);
        }
        return deleted;
    }
}
