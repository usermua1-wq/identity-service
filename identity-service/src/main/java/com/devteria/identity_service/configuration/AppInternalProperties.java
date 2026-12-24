package com.devteria.identity_service.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param key secret the other services send in X-Service-Key to call /internal/** (environment variable
 *            INTERNAL_API_KEY)
 */
@ConfigurationProperties(prefix = "app.internal")
public record AppInternalProperties(String key) {
    static final int MIN_LENGTH = 32;

    public AppInternalProperties {
        if (key == null || key.trim().length() < MIN_LENGTH) {
            throw new IllegalStateException("INTERNAL_API_KEY must have at least " + MIN_LENGTH
                    + " characters. Make one with: openssl rand -hex 32");
        }
        key = key.trim();
    }
}
