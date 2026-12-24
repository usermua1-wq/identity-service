package com.devteria.api_gateway.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.support.ipresolver.RemoteAddressResolver;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import com.devteria.api_gateway.config.AppGatewayProperties.Rule;
import com.devteria.api_gateway.error.ApiErrors;
import com.devteria.api_gateway.error.GatewayError;
import com.devteria.api_gateway.ratelimit.RateLimiter;

import reactor.core.publisher.Mono;

/** Answers 429 (code 2001, with {@code Retry-After}) when a client IP goes over its rule's limit. */
@Component
public class RateLimitFilter implements GlobalFilter, Ordered {
    public static final int ORDER = -150;

    private final RateLimiter limiter;
    private final RemoteAddressResolver addressResolver;
    private final ApiErrors apiErrors;

    public RateLimitFilter(RateLimiter limiter, RemoteAddressResolver addressResolver, ApiErrors apiErrors) {
        this.limiter = limiter;
        this.addressResolver = addressResolver;
        this.apiErrors = apiErrors;
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!limiter.enabled()) {
            return chain.filter(exchange);
        }
        Rule rule = limiter.ruleFor(exchange.getRequest().getPath().pathWithinApplication());
        if (rule == null) {
            return chain.filter(exchange);
        }
        RateLimiter.Decision decision = limiter.tryAcquire(rule, ClientIp.key(exchange, addressResolver));
        if (decision.allowed()) {
            return chain.filter(exchange);
        }
        exchange.getResponse().getHeaders().set(HttpHeaders.RETRY_AFTER, String.valueOf(decision.retryAfterSeconds()));
        return apiErrors.write(exchange, GatewayError.TOO_MANY_REQUESTS);
    }
}
