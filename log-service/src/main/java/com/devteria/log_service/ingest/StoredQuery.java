package com.devteria.log_service.ingest;

import java.util.List;

/** One statement as kept in {@code request_logs.queries_json}; its pretty SQL is made when it is read. */
public record StoredQuery(String sql, List<Param> params, long durationMs, boolean success, String error) {

    /** @param value text form, or *** for a masked parameter */
    public record Param(int index, String name, String type, String value) {
    }
}
