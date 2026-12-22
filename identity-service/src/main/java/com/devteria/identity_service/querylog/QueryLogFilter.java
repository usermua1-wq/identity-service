package com.devteria.identity_service.querylog;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Sends the queries of one HTTP request as one record when it ends, with the matched path pattern, the status, the
 * gateway's X-Request-Id and the user. Not sent: requests that ran no query, and the calls the frontend or gateway
 * makes by itself ({@code app.query-log.ignored-apis}), which are not something the user did.
 */
public class QueryLogFilter extends OncePerRequestFilter {
    static final String REQUEST_ID = "X-Request-Id";
    /**
     * {@code X-Query-Log: off} on calls made only to serve the query-log screen (the gateway's token check and the
     * log service's ADMIN check): their queries are not logged. The gateway drops this header from clients.
     */
    static final String QUERY_LOG = "X-Query-Log";

    private final QueryLogBuffer buffer;
    private final Clock clock;
    private final String serviceName;
    private final Set<String> ignoredApis;

    public QueryLogFilter(QueryLogBuffer buffer, AppQueryLogProperties properties, Clock clock) {
        this.buffer = buffer;
        this.clock = clock;
        this.serviceName = properties.serviceName();
        this.ignoredApis = Set.copyOf(properties.ignoredApis());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if ("off".equalsIgnoreCase(request.getHeader(QUERY_LOG))) {
            chain.doFilter(request, response);
            return;
        }
        Instant started = Instant.now(clock);
        QueryLogContext context = QueryLogContext.open();
        try {
            chain.doFilter(request, response);
        } finally {
            QueryLogContext.close();
            Object matched = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
            String pattern = matched instanceof String p ? p : null;
            if (!context.queries.isEmpty() && !ignoredApis.contains(request.getMethod() + " " + pattern)) {
                String requestId = request.getHeader(REQUEST_ID);
                if (requestId == null) {
                    requestId = response.getHeader(REQUEST_ID);
                }
                buffer.offer(new RequestEvent(serviceName, started, request.getMethod(),
                        request.getRequestURI().substring(request.getContextPath().length()), pattern,
                        response.getStatus(), requestId, context.username, List.copyOf(context.queries),
                        context.omitted));
            }
        }
    }
}
