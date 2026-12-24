package com.devteria.log_service.ingest;

import java.io.IOException;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.devteria.log_service.storage.LogFiles;

/** Every hour deletes the log files that are too old or too much; see {@link LogFiles#purge()}. */
@Component
public class RetentionJob {
    private final LogFiles files;

    public RetentionJob(LogFiles files) {
        this.files = files;
    }

    @Scheduled(cron = "${app.retention.cron:0 0 * * * *}")
    public int purge() throws IOException {
        return files.purge();
    }
}
