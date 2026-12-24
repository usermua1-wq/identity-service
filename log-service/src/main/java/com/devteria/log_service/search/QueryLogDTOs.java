package com.devteria.log_service.search;

import java.util.List;

import com.devteria.log_service.storage.RequestLog;
import com.devteria.log_service.storage.StoredQuery;

/** Response shapes of the search API; a row of the result list is a {@link RequestLog}. */
public final class QueryLogDTOs {
    private QueryLogDTOs() {
    }

    /** One action in full: every statement in the order it ran. */
    public record Detail(RequestLog summary, List<Query> queries) {
    }

    public record Query(int index, String statementType, List<String> tables, long durationMs, boolean success,
            String error, String prettySql, String rawSql, List<StoredQuery.Param> params) {
    }

    public record Api(String service, String apiName, String httpMethod, String pathPattern) {
    }

    /** Values the filter dropdowns offer. */
    public record Facets(List<String> services, List<Api> apis, List<String> tables, List<String> statementTypes) {
    }
}
