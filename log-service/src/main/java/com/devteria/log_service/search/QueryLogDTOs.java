package com.devteria.log_service.search;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import com.devteria.log_service.entity.QueryLog;

/** Response shapes of the search API. */
public final class QueryLogDTOs {
    private QueryLogDTOs() {
    }

    /** A row of the result list: no full SQL, just a one-line preview. */
    public record Summary(Long id, Instant occurredAt, String service, String source, String apiName,
            String httpMethod, String pathPattern, String path, Integer httpStatus, String requestId,
            String username, String statementType, List<String> tables, long durationMs, boolean success,
            String error, String sqlPreview) {

        static Summary of(QueryLog q) {
            return new Summary(q.getId(), q.getOccurredAt(), q.getService(), q.getSource(), q.getApiName(),
                    q.getHttpMethod(), q.getPathPattern(), q.getPath(), q.getHttpStatus(), q.getRequestId(),
                    q.getUsername(), q.getStatementType(), splitTables(q.getTables()), q.getDurationMs(), q.isSuccess(),
                    q.getError(), preview(q.getRawSql()));
        }
    }

    /** One query in full: pretty SQL, raw SQL and the named parameters. */
    public record Detail(Summary summary, String thread, String prettySql, String rawSql,
            List<Map<String, Object>> params) {
    }

    public record Api(String service, String apiName, String httpMethod, String pathPattern) {
    }

    /** Values the filter dropdowns offer. */
    public record Facets(List<String> services, List<Api> apis, List<String> tables, List<String> statementTypes,
            List<String> sources) {
    }

    static List<String> splitTables(String joined) {
        if (joined == null) {
            return List.of();
        }
        return Arrays.stream(joined.split(",")).filter(s -> !s.isBlank()).toList();
    }

    static String preview(String sql) {
        if (sql == null) {
            return null;
        }
        String flat = sql.replaceAll("\\s+", " ").trim();
        return flat.length() <= 160 ? flat : flat.substring(0, 160) + "…";
    }
}
