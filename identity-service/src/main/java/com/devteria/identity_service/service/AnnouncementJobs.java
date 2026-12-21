package com.devteria.identity_service.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** AD-11: sends scheduled announcements once their time has come (every minute by default). */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnnouncementJobs {
    private final AnnouncementService announcementService;

    @Scheduled(cron = "${app.announcements.send-cron:0 * * * * *}")
    public void sendDue() {
        int sent = announcementService.sendDue();
        if (sent > 0) {
            log.info("Scheduled announcements sent: {}", sent);
        }
    }
}
