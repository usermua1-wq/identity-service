package com.devteria.identity_service.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Account rules from the spec, as configurable values (app.security.* in application.yaml).
 *
 * @param maxFailedLogins   BR-02: failed logins in a row before the temporary lock
 * @param lockDuration      BR-02: how long the temporary lock lasts
 * @param minPasswordLength shortest password accepted
 */
@ConfigurationProperties(prefix = "app.security")
public record AppSecurityProperties(
        @DefaultValue("5") int maxFailedLogins,
        @DefaultValue("15m") Duration lockDuration,
        @DefaultValue("8") int minPasswordLength) {
}
