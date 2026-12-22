package com.devteria.identity_service.querylog;

import java.lang.reflect.Method;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import net.ttddyy.dsproxy.ExecutionInfo;
import net.ttddyy.dsproxy.QueryInfo;
import net.ttddyy.dsproxy.listener.QueryExecutionListener;
import net.ttddyy.dsproxy.proxy.ParameterSetOperation;

/**
 * Called by datasource-proxy after every statement. While a controller handles an HTTP request the query joins the
 * request's {@link QueryLogContext}; anything else (jobs, startup, @Async work, token checks) is not a user's action
 * and is ignored. A batch gives one query per set of values.
 */
public class QueryCaptureListener implements QueryExecutionListener {
    private final AppQueryLogProperties properties;

    public QueryCaptureListener(AppQueryLogProperties properties) {
        this.properties = properties;
    }

    @Override
    public void beforeQuery(ExecutionInfo execInfo, List<QueryInfo> queryInfoList) {
        // nothing to do before
    }

    @Override
    public void afterQuery(ExecutionInfo exec, List<QueryInfo> queries) {
        try {
            capture(exec, queries);
        } catch (RuntimeException ignored) {
            // logging must never break the query it watches
        }
    }

    private void capture(ExecutionInfo exec, List<QueryInfo> queries) {
        QueryLogContext context = QueryLogContext.current();
        if (context == null || !context.recording) {
            return;
        }
        String error = exec.getThrowable() == null ? null : String.valueOf(exec.getThrowable().getMessage());
        long elapsed = exec.getElapsedTime(); // of the whole call: counted once, on its first query
        for (QueryInfo query : queries) {
            List<List<ParameterSetOperation>> sets = query.getParametersList();
            if (sets == null || sets.isEmpty()) {
                sets = List.of(List.of());
            }
            for (List<ParameterSetOperation> set : sets) {
                if (context.queries.size() < properties.maxQueriesPerRequest()) {
                    context.queries.add(new RequestEvent.Query(query.getQuery(), params(set), elapsed,
                            exec.isSuccess(), error));
                    elapsed = 0;
                } else {
                    context.omitted++;
                }
            }
        }
    }

    /** The values set with setXxx(index, value), in index order. setNull gives null. */
    List<RequestEvent.Param> params(List<ParameterSetOperation> operations) {
        Map<Integer, RequestEvent.Param> byIndex = new TreeMap<>();
        for (ParameterSetOperation op : operations) {
            Method method = op.getMethod();
            Object[] args = op.getArgs();
            if (method == null || args == null || args.length == 0 || !(args[0] instanceof Integer index)
                    || !method.getName().startsWith("set")) {
                continue;
            }
            boolean setNull = method.getName().equals("setNull");
            byIndex.put(index, toParam(setNull || args.length < 2 ? null : args[1]));
        }
        return new ArrayList<>(byIndex.values());
    }

    RequestEvent.Param toParam(Object value) {
        if (value == null) {
            return new RequestEvent.Param("null", null);
        }
        String type;
        String text;
        if (value instanceof Number) {
            type = "number";
            text = value instanceof java.math.BigDecimal big ? big.toPlainString() : value.toString();
        } else if (value instanceof Boolean) {
            type = "boolean";
            text = value.toString();
        } else if (value instanceof java.sql.Date || value instanceof LocalDate) {
            type = "date";
            text = value.toString();
        } else if (value instanceof java.sql.Time || value instanceof LocalTime) {
            type = "time";
            text = value.toString();
        } else if (value instanceof java.sql.Timestamp ts) {
            type = "timestamp";
            text = ts.toLocalDateTime().toString().replace('T', ' ');
        } else if (value instanceof LocalDateTime ldt) {
            type = "timestamp";
            text = ldt.toString().replace('T', ' ');
        } else if (value instanceof Instant || value instanceof OffsetDateTime || value instanceof ZonedDateTime) {
            type = "timestamp";
            text = value.toString();
        } else if (value instanceof byte[] bytes) {
            type = "bytes";
            text = HexFormat.of().withUpperCase().formatHex(bytes, 0, Math.min(bytes.length, properties.maxParamLength() / 2));
        } else if (value instanceof CharSequence || value instanceof Character || value instanceof Enum<?>
                || value instanceof java.util.UUID) {
            type = "string";
            text = value.toString();
        } else {
            type = value.getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("clob") ? "string" : "object";
            text = String.valueOf(value);
        }
        if (text.length() > properties.maxParamLength()) {
            text = text.substring(0, properties.maxParamLength());
        }
        return new RequestEvent.Param(type, text);
    }
}
