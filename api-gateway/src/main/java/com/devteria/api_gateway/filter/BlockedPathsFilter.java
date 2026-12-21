package com.devteria.api_gateway.filter;

import java.util.List;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import com.devteria.api_gateway.config.AppGatewayProperties;
import com.devteria.api_gateway.error.ApiErrors;
import com.devteria.api_gateway.error.GatewayError;

import reactor.core.publisher.Mono;

/**
 * Keeps service-to-service endpoints off the internet: a request matching {@code app.gateway.blocked-paths} is
 * answered 404 (code 2004), like an unknown API, before rate limiting or token checks. Services call each other
 * directly on the internal network, never through the gateway.
 */
@Component
public class BlockedPathsFilter implements GlobalFilter, Ordered {
    public static final int ORDER = -200;

    private final List<PathPattern> blocked;
    private final ApiErrors apiErrors;

    public BlockedPathsFilter(AppGatewayProperties properties, ApiErrors apiErrors) {
        this.apiErrors = apiErrors;
        PathPatternParser parser = PathPatternParser.defaultInstance;
        this.blocked = properties.blockedPaths().stream().map(parser::parse).toList();
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        var path = exchange.getRequest().getPath().pathWithinApplication();
        if (blocked.stream().anyMatch(p -> p.matches(path))) {
            return apiErrors.write(exchange, GatewayError.NOT_FOUND);
        }
        return chain.filter(exchange);
    }
}
