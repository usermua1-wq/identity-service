package com.devteria.identity_service.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/** @param uri finance-service, with its context path (app.finance.uri) */
@ConfigurationProperties(prefix = "app.finance")
public record AppFinanceProperties(@DefaultValue("http://localhost:8092/finance") String uri,
                                   @DefaultValue("3s") Duration connectTimeout,
                                   @DefaultValue("10s") Duration readTimeout) {
}
