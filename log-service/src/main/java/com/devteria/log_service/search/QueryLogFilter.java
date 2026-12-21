package com.devteria.log_service.search;

import java.time.Instant;

/**
 * Search filters; every filter given narrows the result (AND).
 *
 * @param from          occurred at or after (ISO-8601 instant)
 * @param to            occurred before
 * @param service       module, exact (identity-service)
 * @param api           API name, exact or prefix: {@code admin} → every admin API, {@code admin.classes} → every
 *                      class API, {@code admin.classes.close} → that one
 * @param httpMethod    exact
 * @param path          part of the request path or path pattern
 * @param statementType SELECT, INSERT, UPDATE, DELETE, OTHER
 * @param table         a table the statement names, exact
 * @param username      exact
 * @param requestId     exact: every query of one request
 * @param source        REQUEST, JOB, STARTUP, BACKGROUND
 * @param minDurationMs slow queries: duration at least this
 * @param success       true: only ones that worked; false: only failures
 * @param text          part of the SQL text (raw, case-insensitive)
 */
public record QueryLogFilter(
        Instant from,
        Instant to,
        String service,
        String api,
        String httpMethod,
        String path,
        String statementType,
        String table,
        String username,
        String requestId,
        String source,
        Long minDurationMs,
        Boolean success,
        String text) {
}
