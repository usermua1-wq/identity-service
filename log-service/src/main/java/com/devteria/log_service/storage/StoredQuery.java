package com.devteria.log_service.storage;

import java.util.List;

/** One statement as kept on the {@code @queries} line of a log file; its pretty SQL is made when it is read. */
public record StoredQuery(String sql, List<Param> params, long durationMs, boolean success, String error) {

    /** @param value text form, or *** for a masked parameter */
    public record Param(int index, String name, String type, String value) {
    }
}
