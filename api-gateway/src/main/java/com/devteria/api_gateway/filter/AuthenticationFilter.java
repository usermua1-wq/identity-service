package com.devteria.api_gateway.filter;

import java.util.List;
import java.util.Map;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import com.devteria.api_gateway.config.AppGatewayProperties;
import com.devteria.api_gateway.error.ApiErrors;
import com.devteria.api_gateway.error.GatewayError;
import com.fasterxml.jackson.databind.JsonNode;

import reactor.core.publisher.Mono;

/**
 * First check of the token at the edge: every routed request, except the public paths and CORS preflights, must
 * carry {@code Authorization: Bearer <token>} that the identity service's {@code /auth/verify} accepts (signature,
 * expiry, logout deny list). Otherwise the gateway answers 401 (code 1007) and the request never reaches a service.
 * <p>
 * This is not the whole of access control: the services still check the token themselves, plus roles, locks,
 * forced password changes and data scope. The token is forwarded unchanged.
 */
@Component
public class AuthenticationFilter implements GlobalFilter, Ordered {
    public static final int ORDER = -100;
    private static final String BEARER = "Bearer ";

    private final List<PathPattern> publicPaths;
    private final List<PathPattern> unloggedPaths;
    private final AppGatewayProperties properties;
    private final WebClient webClient;
    private final ApiErrors apiErrors;

    public AuthenticationFilter(AppGatewayProperties properties, WebClient identityWebClient, ApiErrors apiErrors) {
        this.properties = properties;
        this.webClient = identityWebClient;
        this.apiErrors = apiErrors;
        PathPatternParser parser = PathPatternParser.defaultInstance;
        this.publicPaths = properties.publicPaths().stream().map(parser::parse).toList();
        this.unloggedPaths = properties.unloggedPaths().stream().map(parser::parse).toList();
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        var request = exchange.getRequest();
        if (HttpMethod.OPTIONS.equals(request.getMethod())
                || publicPaths.stream().anyMatch(p -> p.matches(request.getPath().pathWithinApplication()))) {
            return chain.filter(exchange);
        }
        String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.regionMatches(true, 0, BEARER, 0, BEARER.length())
                || header.substring(BEARER.length()).isBlank()) {
            return apiErrors.write(exchange, GatewayError.UNAUTHENTICATED);
        }
        String token = header.substring(BEARER.length()).trim();
        boolean unlogged = unloggedPaths.stream()
                .anyMatch(p -> p.matches(request.getPath().pathWithinApplication()));
        return verify(token, unlogged).flatMap(valid -> valid
                ? chain.filter(exchange)
                : apiErrors.write(exchange, GatewayError.UNAUTHENTICATED));
    }

    /** Asks the identity service; any non-2xx answer counts as "can't tell", which surfaces as 503. */
    private Mono<Boolean> verify(String token, boolean unlogged) {
        return webClient.post()
                .uri(properties.verifyUri())
                .headers(h -> {
                    if (unlogged) {
                        h.set(RequestIdFilter.QUERY_LOG, "off");
                    }
                })
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("token", token))
                .retrieve()
                .onStatus(status -> !status.is2xxSuccessful(),
                        response -> Mono.error(new IdentityUnavailableException(response.statusCode().value())))
                .bodyToMono(JsonNode.class)
                .timeout(properties.verifyTimeout())
                .map(body -> body.path("result").path("valid").asBoolean(false));
    }

    /** The identity service answered the verify call with an error status. */
    static final class IdentityUnavailableException extends java.net.ConnectException {
        IdentityUnavailableException(int status) {
            super("Identity service answered " + status + " to /auth/verify");
        }
    }
}
