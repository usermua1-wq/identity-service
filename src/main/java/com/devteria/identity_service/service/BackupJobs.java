package com.devteria.identity_service.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** AD-13: the nightly backup. A failure is logged; the Admin sees the list of files on the Backup screen. */
@Slf4j
@Component
@RequiredArgsConstructor
public class BackupJobs {
    private final BackupService backupService;

    @Scheduled(cron = "${app.backup.cron:0 30 0 * * *}")
    public void nightly() {
        try {
            backupService.run();
        } catch (RuntimeException e) {
            log.error("Nightly backup failed: {}", e.getMessage());
        }
    }
}
