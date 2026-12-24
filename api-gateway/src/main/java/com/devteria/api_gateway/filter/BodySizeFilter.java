package com.devteria.api_gateway.filter;

import java.util.concurrent.atomic.AtomicLong;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.server.reactive.ServerHttpRequestDecorator;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import com.devteria.api_gateway.config.AppGatewayProperties;
import com.devteria.api_gateway.error.ApiErrors;
import com.devteria.api_gateway.error.GatewayError;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Refuses request bodies over {@code app.gateway.flood.max-body-size} with 413 (code 2006): at once when
 * Content-Length says so, or while reading when the body is chunked and has no declared length.
 */
@Component
public class BodySizeFilter implements GlobalFilter, Ordered {
    public static final int ORDER = InFlightLimitFilter.ORDER + 10;

    private final AppGatewayProperties.Flood settings;
    private final ApiErrors apiErrors;

    public BodySizeFilter(AppGatewayProperties properties, ApiErrors apiErrors) {
        this.settings = properties.flood();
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
        long max = settings.maxBodySize().toBytes();
        long declared = exchange.getRequest().getHeaders().getContentLength();
        if (declared > max) {
            return apiErrors.write(exchange, GatewayError.BODY_TOO_LARGE);
        }
        if (declared >= 0) {
            return chain.filter(exchange); // the HTTP decoder never reads more than the declared length
        }
        AtomicLong read = new AtomicLong();
        return chain.filter(exchange.mutate().request(new ServerHttpRequestDecorator(exchange.getRequest()) {
            @Override
            public Flux<DataBuffer> getBody() {
                return super.getBody().handle((buffer, sink) -> {
                    if (read.addAndGet(buffer.readableByteCount()) > max) {
                        DataBufferUtils.release(buffer);
                        sink.error(new BodyTooLargeException());
                    } else {
                        sink.next(buffer);
                    }
                });
            }
        }).build());
    }

    /** Turned into 413 by {@code GatewayErrorHandler}. */
    public static final class BodyTooLargeException extends RuntimeException {
        BodyTooLargeException() {
            super("Request body is over the limit", null, false, false);
        }
    }
}
