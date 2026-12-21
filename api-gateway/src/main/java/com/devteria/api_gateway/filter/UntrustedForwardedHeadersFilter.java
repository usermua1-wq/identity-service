package com.devteria.api_gateway.filter;

import java.util.List;

import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;

import com.devteria.api_gateway.config.AppGatewayProperties;

import reactor.core.publisher.Mono;

/**
 * With no trusted proxy in front ({@code app.gateway.trusted-proxies: 0}), forwarded headers sent by the client
 * are dropped, so a client can't fake the IP that the services record in their audit log. The gateway then adds
 * its own {@code X-Forwarded-For} with the real client address when it forwards the request.
 */
@Component
public class UntrustedForwardedHeadersFilter implements WebFilter, Ordered {
    private static final List<String> HEADERS = List.of(
            "Forwarded", "X-Forwarded-For", "X-Forwarded-Host", "X-Forwarded-Proto", "X-Forwarded-Port",
            "X-Forwarded-Prefix", "X-Real-IP");

    private final AppGatewayProperties properties;

    public UntrustedForwardedHeadersFilter(AppGatewayProperties properties) {
        this.properties = properties;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        if (properties.trustedProxies() > 0
                || HEADERS.stream().noneMatch(exchange.getRequest().getHeaders()::containsKey)) {
            return chain.filter(exchange);
        }
        return chain.filter(exchange.mutate()
                .request(r -> r.headers(h -> HEADERS.forEach(h::remove)))
                .build());
    }
}
