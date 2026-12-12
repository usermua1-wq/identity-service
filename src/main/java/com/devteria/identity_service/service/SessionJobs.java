package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppSessionProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * AD-06: keeps the configured weeks of sessions generated, every night and once at startup (so a server that was
 * off at night, or classes created before sessions existed, don't leave gaps).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SessionJobs {
    private final SessionGenerator sessionGenerator;
    private final AppSessionProperties properties;

    @Scheduled(cron = "${app.sessions.generate-cron:0 0 1 * * *}")
    public void generateSessions() {
        int created = sessionGenerator.generateAhead(null);
        log.info("Session generation: {} new sessions", created);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void generateOnStartup() {
        if (properties.generateOnStartup()) {
            generateSessions();
        }
    }
}
