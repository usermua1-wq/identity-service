package com.devteria.identity_service.querylog;

import java.io.IOException;

import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Collects the queries of one HTTP request and, when it ends, tags them with what only the end knows: the matched
 * path pattern, the status, the gateway's X-Request-Id and the user ({@link QueryLogUserInterceptor}). It runs
 * before Spring Security, so the queries of token checks and account loading are included.
 */
public class QueryLogFilter extends OncePerRequestFilter {
    static final String REQUEST_ID = "X-Request-Id";

    private final QueryLogBuffer buffer;

    public QueryLogFilter(QueryLogBuffer buffer) {
        this.buffer = buffer;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        QueryLogContext context = QueryLogContext.open();
        try {
            chain.doFilter(request, response);
        } finally {
            QueryLogContext.close();
            if (!context.events.isEmpty() || context.dropped > 0) {
                String path = request.getRequestURI().substring(request.getContextPath().length());
                Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
                String requestId = request.getHeader(REQUEST_ID);
                if (requestId == null) {
                    requestId = response.getHeader(REQUEST_ID);
                }
                for (QueryEvent event : context.events) {
                    buffer.offer(event.withRequest(request.getMethod(), path,
                            pattern instanceof String p ? p : null, response.getStatus(), requestId,
                            context.username));
                }
                buffer.addDropped(context.dropped);
            }
        }
    }
}
