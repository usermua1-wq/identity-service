package com.devteria.api_gateway.config;

import java.time.Clock;

import org.springframework.cloud.gateway.support.ipresolver.RemoteAddressResolver;
import org.springframework.cloud.gateway.support.ipresolver.XForwardedRemoteAddressResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class GatewayConfig {

    /** Business time; tests replace it to move time. */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    /** Finds the client's IP, trusting X-Forwarded-For only as far as the configured proxies. */
    @Bean
    public RemoteAddressResolver clientAddressResolver(AppGatewayProperties properties) {
        return properties.trustedProxies() > 0
                ? XForwardedRemoteAddressResolver.maxTrustedIndex(properties.trustedProxies())
                : new RemoteAddressResolver() {
                };
    }

    @Bean
    public WebClient identityWebClient(WebClient.Builder builder) {
        return builder.build();
    }
}
