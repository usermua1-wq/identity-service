package com.devteria.identity_service.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Phase 3 rules as configurable values (app.sessions.* in application.yaml).
 *
 * @param generateWeeks          AD-06: how many weeks ahead sessions are generated
 * @param generateCron           when the generation job runs; "-" turns it off
 * @param attendanceEditWindow   BR-05: how long after a session ends its teacher may still change attendance
 * @param maxMakeupsPerMonth     BR-07: makeups per student, per class, per month of the missed session
 * @param absenceNoticeLead      BR-06: how long before a session starts an absence must be reported (0 = until it starts)
 */
@ConfigurationProperties(prefix = "app.sessions")
public record AppSessionProperties(
        @DefaultValue("4") int generateWeeks,
        @DefaultValue("0 0 1 * * *") String generateCron,
        @DefaultValue("24h") Duration attendanceEditWindow,
        @DefaultValue("2") int maxMakeupsPerMonth,
        @DefaultValue("0m") Duration absenceNoticeLead,
        @DefaultValue("true") boolean generateOnStartup,
        /** How far ahead a teacher may register teaching time: the end date is at most today plus this many months. */
        @DefaultValue("3") int registrationMonthsAhead) {
}
