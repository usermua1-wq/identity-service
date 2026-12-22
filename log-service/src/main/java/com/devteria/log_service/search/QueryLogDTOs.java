package com.devteria.log_service.search;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import com.devteria.log_service.entity.RequestLog;
import com.devteria.log_service.ingest.StoredQuery;

/** Response shapes of the search API. */
public final class QueryLogDTOs {
    private QueryLogDTOs() {
    }

    /** A row of the result list: one user action, without its SQL. */
    public record Summary(Long id, Instant occurredAt, String service, String apiName, String httpMethod,
            String pathPattern, String path, Integer httpStatus, String requestId, String username, int queryCount,
            List<String> statementTypes, List<String> tables, long durationMs, boolean success, String error) {

        /** Entity fields {@link #of(Object[])} reads, in order: everything but the two long texts. */
        static final List<String> FIELDS = List.of("id", "occurredAt", "service", "apiName", "httpMethod",
                "pathPattern", "path", "httpStatus", "requestId", "username", "queryCount", "statementTypes", "tables",
                "durationMs", "success", "error");

        static Summary of(Object[] f) {
            return new Summary((Long) f[0], (Instant) f[1], (String) f[2], (String) f[3], (String) f[4],
                    (String) f[5], (String) f[6], (Integer) f[7], (String) f[8], (String) f[9], (Integer) f[10],
                    split((String) f[11]), split((String) f[12]), (Long) f[13], (Boolean) f[14], (String) f[15]);
        }

        static Summary of(RequestLog r) {
            return new Summary(r.getId(), r.getOccurredAt(), r.getService(), r.getApiName(), r.getHttpMethod(),
                    r.getPathPattern(), r.getPath(), r.getHttpStatus(), r.getRequestId(), r.getUsername(),
                    r.getQueryCount(), split(r.getStatementTypes()), split(r.getTables()), r.getDurationMs(),
                    r.isSuccess(), r.getError());
        }
    }

    /** One action in full: every statement in the order it ran. */
    public record Detail(Summary summary, List<Query> queries) {
    }

    public record Query(int index, String statementType, List<String> tables, long durationMs, boolean success,
            String error, String prettySql, String rawSql, List<StoredQuery.Param> params) {
    }

    public record Api(String service, String apiName, String httpMethod, String pathPattern) {
    }

    /** Values the filter dropdowns offer. */
    public record Facets(List<String> services, List<Api> apis, List<String> tables, List<String> statementTypes) {
    }

    static List<String> split(String joined) {
        return joined == null ? List.of() : Arrays.stream(joined.split(",")).filter(s -> !s.isBlank()).toList();
    }
}
