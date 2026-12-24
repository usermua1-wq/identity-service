package com.devteria.log_service.storage;

import java.time.Instant;
import java.util.List;

/**
 * One user action (one API call) without its SQL: the {@code @info} line of a log file, and a row of the result list.
 *
 * @param occurredAt     when the request arrived
 * @param service        the module that handled it, e.g. identity-service
 * @param apiName        convention name of the API ({@code admin.classes.list})
 * @param queryCount     statements the request ran, including ones too many to keep
 * @param statementTypes kinds of statement it ran (SELECT, UPDATE…)
 * @param durationMs     time spent in the database, all statements together
 * @param success        false if any statement failed
 * @param error          message of the first statement that failed
 */
public record RequestLog(long id, Instant occurredAt, String service, String apiName, String httpMethod,
        String pathPattern, String path, Integer httpStatus, String requestId, String username, int queryCount,
        List<String> statementTypes, List<String> tables, long durationMs, boolean success, String error) {

    public RequestLog {
        statementTypes = statementTypes == null ? List.of() : List.copyOf(statementTypes);
        tables = tables == null ? List.of() : List.copyOf(tables);
    }

    public RequestLog withId(long newId) {
        return new RequestLog(newId, occurredAt, service, apiName, httpMethod, pathPattern, path, httpStatus,
                requestId, username, queryCount, statementTypes, tables, durationMs, success, error);
    }
}
