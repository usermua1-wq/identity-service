package com.devteria.identity_service.querylog;

import java.util.ArrayList;
import java.util.List;

/**
 * The queries of the HTTP request running on this thread. {@link QueryLogFilter} opens it, the capture listener
 * adds to it, and the filter sends them all once the status and the matched pattern are known.
 */
final class QueryLogContext {
    private static final ThreadLocal<QueryLogContext> CURRENT = new ThreadLocal<>();

    final List<QueryEvent> events = new ArrayList<>();
    String username;
    int dropped;

    private QueryLogContext() {
    }

    static QueryLogContext open() {
        QueryLogContext context = new QueryLogContext();
        CURRENT.set(context);
        return context;
    }

    static QueryLogContext current() {
        return CURRENT.get();
    }

    static void close() {
        CURRENT.remove();
    }
}
