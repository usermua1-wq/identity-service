package com.devteria.identity_service.querylog;

import java.time.Instant;
import java.util.List;

/**
 * One executed statement, in the shape the log service accepts ({@code POST /log/internal/queries}). Request
 * fields are filled in when the request ends ({@link #withRequest}).
 */
public record QueryEvent(
        String service,
        Instant occurredAt,
        long durationMs,
        boolean success,
        String error,
        String sql,
        List<Param> params,
        String source,
        String apiName,
        String httpMethod,
        String path,
        String pathPattern,
        Integer httpStatus,
        String requestId,
        String username,
        String thread) {

    /** A bound value: type is string, number, boolean, null, date, time, timestamp, bytes (hex) or object. */
    public record Param(String type, String value) {
    }

    QueryEvent withRequest(String httpMethod, String path, String pathPattern, Integer httpStatus, String requestId,
            String username) {
        return new QueryEvent(service, occurredAt, durationMs, success, error, sql, params, "REQUEST", null,
                httpMethod, path, pathPattern, httpStatus, requestId, username, thread);
    }
}
