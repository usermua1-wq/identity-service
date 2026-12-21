package com.devteria.log_service.ingest;

import java.time.Instant;
import java.util.List;

/**
 * One executed statement as a service sends it ({@code POST /log/internal/queries}).
 *
 * @param service     module that ran it, e.g. identity-service
 * @param occurredAt  when it finished
 * @param durationMs  time spent in the driver
 * @param success     false if the driver threw
 * @param error       the exception message when it failed
 * @param sql         the statement with {@code ?} placeholders
 * @param params      bound values in placeholder order
 * @param source      REQUEST, JOB, STARTUP or BACKGROUND
 * @param apiName     given for jobs and background work; for requests the log service derives it
 * @param httpMethod  request method (REQUEST only)
 * @param path        request path without the context path
 * @param pathPattern matched pattern without the context path, e.g. {@code /admin/classes/{classId}}
 * @param httpStatus  response status
 * @param requestId   X-Request-Id from the gateway
 * @param username    logged-in user, if any
 * @param thread      thread name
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

    /**
     * A bound value.
     *
     * @param type  string, number, boolean, null, date, time, timestamp, bytes (value in hex) or object
     * @param value text form of the value (null for type null)
     */
    public record Param(String type, String value) {
    }
}
