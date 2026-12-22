package com.devteria.identity_service.querylog;

import java.util.ArrayList;
import java.util.List;

/**
 * The queries of the HTTP request running on this thread. {@link QueryLogFilter} opens it,
 * {@link QueryLogUserInterceptor} starts the recording when the controller is about to run, the capture listener
 * adds to it, and the filter sends it all as one record once the status is known.
 */
final class QueryLogContext {
    private static final ThreadLocal<QueryLogContext> CURRENT = new ThreadLocal<>();

    final List<RequestEvent.Query> queries = new ArrayList<>();
    /** False until the controller runs: token checks and account loading are not part of the user's action. */
    boolean recording;
    String username;
    int omitted;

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
