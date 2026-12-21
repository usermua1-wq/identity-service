package com.devteria.identity_service.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Phase 6 email (app.mail.*). The SMTP server itself is configured under spring.mail.* (host, port, username,
 * password). Off by default: in-web notifications are always on, email is optional.
 *
 * @param enabled        send every notification by email too, to users with an email address
 * @param from           the sender address
 * @param subjectPrefix  put before each subject
 */
@ConfigurationProperties(prefix = "app.mail")
public record AppMailProperties(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("no-reply@localhost") String from,
        @DefaultValue("[Trung tâm] ") String subjectPrefix) {
}
