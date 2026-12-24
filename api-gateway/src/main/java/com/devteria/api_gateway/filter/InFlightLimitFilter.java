package com.devteria.api_gateway.filter;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.support.ipresolver.RemoteAddressResolver;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import com.devteria.api_gateway.config.AppGatewayProperties;
import com.devteria.api_gateway.error.ApiErrors;
import com.devteria.api_gateway.error.GatewayError;

import reactor.core.publisher.Mono;

/**
 * Caps the requests being handled at the same moment, so a flood from many IPs (each under its rate limit) can't
 * use up the services' threads and database connections. Over the client's own share → 429 (code 2001); gateway
 * full → 503 (code 2005) at once instead of queueing. Public paths (login...) have a smaller share of their own,
 * so a flood of logins leaves room for people who are already logged in.
 */
@Component
public class InFlightLimitFilter implements GlobalFilter, Ordered {
    public static final int ORDER = RateLimitFilter.ORDER + 10;
    private static final String RETRY_SECONDS = "5";

    private final AppGatewayProperties.Flood settings;
    private final List<PathPattern> publicPaths;
    private final RemoteAddressResolver addressResolver;
    private final ApiErrors apiErrors;
    private final AtomicInteger total = new AtomicInteger();
    private final AtomicInteger publicTotal = new AtomicInteger();
    private final ConcurrentMap<String, Integer> byClient = new ConcurrentHashMap<>();

    public InFlightLimitFilter(AppGatewayProperties properties, RemoteAddressResolver addressResolver,
            ApiErrors apiErrors) {
        this.settings = properties.flood();
        this.publicPaths = properties.publicPaths().stream().map(PathPatternParser.defaultInstance::parse).toList();
        this.addressResolver = addressResolver;
        this.apiErrors = apiErrors;
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!settings.enabled()) {
            return chain.filter(exchange);
        }
        String client = ClientIp.key(exchange, addressResolver);
        var path = exchange.getRequest().getPath().pathWithinApplication();
        boolean isPublic = publicPaths.stream().anyMatch(p -> p.matches(path));
        return Mono.defer(() -> {
            GatewayError refused = acquire(client, isPublic);
            if (refused != null) {
                exchange.getResponse().getHeaders().set(HttpHeaders.RETRY_AFTER, RETRY_SECONDS);
                return apiErrors.write(exchange, refused);
            }
            // doFinally also runs when the client goes away in the middle
            return chain.filter(exchange).doFinally(signal -> release(client, isPublic));
        });
    }

    /** Takes a place in every count; null when there was room, else why not (and nothing is taken). */
    private GatewayError acquire(String client, boolean isPublic) {
        int mine = byClient.merge(client, 1, Integer::sum);
        int all = total.incrementAndGet();
        int open = isPublic ? publicTotal.incrementAndGet() : 0;
        GatewayError refused = mine > settings.maxInFlightPerClient() ? GatewayError.TOO_MANY_REQUESTS
                : all > settings.maxInFlight() || open > settings.maxInFlightPublic() ? GatewayError.OVERLOADED
                : null;
        if (refused != null) {
            release(client, isPublic);
        }
        return refused;
    }

    private void release(String client, boolean isPublic) {
        total.decrementAndGet();
        if (isPublic) {
            publicTotal.decrementAndGet();
        }
        byClient.computeIfPresent(client, (k, n) -> n > 1 ? n - 1 : null);
    }
}
