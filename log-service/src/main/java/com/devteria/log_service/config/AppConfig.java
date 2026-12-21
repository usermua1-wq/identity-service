package com.devteria.log_service.config;

import java.time.Clock;

import org.springframework.boot.web.client.ClientHttpRequestFactories;
import org.springframework.boot.web.client.ClientHttpRequestFactorySettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class AppConfig {

    /** Business time; tests replace it. */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    /** Client for the identity service (ADMIN check). */
    @Bean
    public RestClient identityRestClient(RestClient.Builder builder, AppLogProperties properties) {
        var settings = ClientHttpRequestFactorySettings.DEFAULTS
                .withConnectTimeout(properties.identityTimeout())
                .withReadTimeout(properties.identityTimeout());
        return builder.requestFactory(ClientHttpRequestFactories.get(settings)).build();
    }
}
