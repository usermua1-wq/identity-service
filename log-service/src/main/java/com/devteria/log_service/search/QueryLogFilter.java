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
 * @param statementType the action ran at least one: SELECT, INSERT, UPDATE, DELETE, OTHER
 * @param table         a table one of its statements names, exact
 * @param username      exact
 * @param requestId     exact
 * @param minDurationMs slow actions: total time in the database at least this
 * @param success       true: every statement worked; false: one failed
 * @param text          part of the SQL text as shown (case-insensitive)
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
        Long minDurationMs,
        Boolean success,
        String text) {
}
