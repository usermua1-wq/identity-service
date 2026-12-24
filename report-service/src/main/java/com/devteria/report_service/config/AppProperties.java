package com.devteria.report_service.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Settings under app.* (application.yaml explains each). */
@ConfigurationProperties(prefix = "app")
public record AppProperties(String serviceKey, String identityUri, String financeUri,
                            @DefaultValue("3s") Duration connectTimeout, @DefaultValue("30s") Duration readTimeout) {
    public AppProperties {
        if (serviceKey == null || serviceKey.isBlank()) {
            throw new IllegalStateException("INTERNAL_API_KEY is missing");
        }
        serviceKey = serviceKey.trim();
    }
}
