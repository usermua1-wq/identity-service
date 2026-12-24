package com.devteria.finance_service.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Settings under app.* (application.yaml explains each).
 *
 * @param serviceKey shared by our services for /internal/** (environment variable INTERNAL_API_KEY): sent to the
 *                   identity service, and asked of whoever calls this service's own /internal/**
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(String serviceKey, String identityUri,
                            @DefaultValue("3s") Duration connectTimeout, @DefaultValue("30s") Duration readTimeout) {
    static final int MIN_KEY_LENGTH = 32;

    public AppProperties {
        if (serviceKey == null || serviceKey.trim().length() < MIN_KEY_LENGTH) {
            throw new IllegalStateException("INTERNAL_API_KEY must have at least " + MIN_KEY_LENGTH
                    + " characters. Make one with: openssl rand -hex 32");
        }
        serviceKey = serviceKey.trim();
    }
}
