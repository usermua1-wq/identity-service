package com.devteria.api_gateway.error;

import java.net.ConnectException;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;

import com.devteria.api_gateway.filter.BodySizeFilter.BodyTooLargeException;

import reactor.core.publisher.Mono;

/**
 * Turns failures inside the gateway into an {@code ApiResponse}-shaped body instead of Spring's default error
 * page: a service that can't be reached → 503 (2002), one that answers too slowly → 504 (2003), no route → 404
 * (2004). Runs before Spring Boot's own handler (order -2).
 */
@Component
@Order(-2)
public class GatewayErrorHandler implements ErrorWebExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GatewayErrorHandler.class);

    private final ApiErrors apiErrors;

    public GatewayErrorHandler(ApiErrors apiErrors) {
        this.apiErrors = apiErrors;
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(ex);
        }
        String path = exchange.getRequest().getPath().value();
        if (hasCause(ex, BodyTooLargeException.class)) {
            return apiErrors.write(exchange, GatewayError.BODY_TOO_LARGE);
        }
        if (hasCause(ex, ConnectException.class)) {
            log.warn("Service unavailable for {}: {}", path, ex.getMessage());
            return apiErrors.write(exchange, GatewayError.SERVICE_UNAVAILABLE);
        }
        if (hasCause(ex, TimeoutException.class) || hasCause(ex, io.netty.handler.timeout.TimeoutException.class)) {
            log.warn("Service timed out for {}: {}", path, ex.getMessage());
            return apiErrors.write(exchange, GatewayError.GATEWAY_TIMEOUT);
        }
        if (ex instanceof ResponseStatusException rse) {
            if (rse.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                return apiErrors.write(exchange, GatewayError.NOT_FOUND);
            }
            if (rse.getStatusCode().value() == HttpStatus.GATEWAY_TIMEOUT.value()) {
                return apiErrors.write(exchange, GatewayError.GATEWAY_TIMEOUT);
            }
            if (rse.getStatusCode().value() == HttpStatus.SERVICE_UNAVAILABLE.value()) {
                return apiErrors.write(exchange, GatewayError.SERVICE_UNAVAILABLE);
            }
            String reason = rse.getReason() != null ? rse.getReason() : rse.getStatusCode().toString();
            return apiErrors.write(exchange, rse.getStatusCode(), GatewayError.UNCATEGORIZED.code(), reason);
        }
        log.error("Unexpected gateway error for {}", path, ex);
        return apiErrors.write(exchange, GatewayError.UNCATEGORIZED);
    }

    private static boolean hasCause(Throwable ex, Class<? extends Throwable> type) {
        for (Throwable t = ex; t != null; t = t.getCause() == t ? null : t.getCause()) {
            if (type.isInstance(t)) {
                return true;
            }
        }
        return false;
    }
}
