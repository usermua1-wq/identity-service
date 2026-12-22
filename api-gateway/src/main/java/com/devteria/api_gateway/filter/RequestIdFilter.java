package com.devteria.api_gateway.filter;

import java.time.Clock;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.support.ipresolver.RemoteAddressResolver;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;

import reactor.core.publisher.Mono;

/**
 * Gives every request an id (the client's {@code X-Request-Id} if it looks sane, otherwise a new UUID), passes it
 * to the service and back to the client, and writes one access-log line per request: method, path, status, time,
 * client IP, id. Runs first, for every request (routes, CORS preflight, actuator, errors).
 */
@Component
public class RequestIdFilter implements WebFilter, Ordered {
    public static final String HEADER = "X-Request-Id";
    /** Service-to-service header: "off" keeps a call's SQL out of the query log. Never accepted from clients. */
    public static final String QUERY_LOG = "X-Query-Log";
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");
    private static final Logger log = LoggerFactory.getLogger("gateway.access");

    private final RemoteAddressResolver addressResolver;
    private final Clock clock;

    public RequestIdFilter(RemoteAddressResolver addressResolver, Clock clock) {
        this.addressResolver = addressResolver;
        this.clock = clock;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String incoming = exchange.getRequest().getHeaders().getFirst(HEADER);
        String requestId = incoming != null && SAFE_ID.matcher(incoming).matches()
                ? incoming
                : UUID.randomUUID().toString();
        ServerWebExchange mutated = exchange.mutate()
                .request(r -> r.headers(h -> {
                    h.set(HEADER, requestId);
                    h.remove(QUERY_LOG); // only the services themselves may switch query logging off
                }))
                .build();
        mutated.getResponse().getHeaders().set(HEADER, requestId);

        long started = clock.millis();
        String method = exchange.getRequest().getMethod().name();
        String path = exchange.getRequest().getPath().value();
        String ip = ClientIp.of(exchange, addressResolver);
        mutated.getResponse().beforeCommit(() -> {
            HttpStatusCode status = mutated.getResponse().getStatusCode();
            log.info("{} {} {} {}ms ip={} id={}", method, path, status == null ? 200 : status.value(),
                    clock.millis() - started, ip, requestId);
            return Mono.empty();
        });
        return chain.filter(mutated);
    }
}
