package com.devteria.identity_service.querylog;

import java.time.Instant;
import java.util.List;

/**
 * One user action (one API call) with every statement it ran, in the shape the log service accepts
 * ({@code POST /log/internal/queries}).
 *
 * @param occurredAt when the request arrived
 * @param omitted    statements left out because the request ran more than {@code max-queries-per-request}
 */
public record RequestEvent(
        String service,
        Instant occurredAt,
        String httpMethod,
        String path,
        String pathPattern,
        Integer httpStatus,
        String requestId,
        String username,
        List<Query> queries,
        int omitted) {

    /** One executed statement: SQL with {@code ?} and the values bound to it. */
    public record Query(String sql, List<Param> params, long durationMs, boolean success, String error) {
    }

    /** A bound value: type is string, number, boolean, null, date, time, timestamp, bytes (hex) or object. */
    public record Param(String type, String value) {
    }
}
