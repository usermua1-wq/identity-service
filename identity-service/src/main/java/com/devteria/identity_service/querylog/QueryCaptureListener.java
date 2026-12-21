package com.devteria.identity_service.querylog;

import java.lang.reflect.Method;
import java.time.Clock;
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
 * Called by datasource-proxy after every statement. Inside an HTTP request the query waits in the request's
 * {@link QueryLogContext}; outside one (scheduled jobs, startup, @Async work) it goes to the buffer at once, named
 * after the application method that ran it ({@link BackgroundNames}). A batch gives one event per set of values.
 */
public class QueryCaptureListener implements QueryExecutionListener {
    private final AppQueryLogProperties properties;
    private final QueryLogBuffer buffer;
    private final Clock clock;

    public QueryCaptureListener(AppQueryLogProperties properties, QueryLogBuffer buffer, Clock clock) {
        this.properties = properties;
        this.buffer = buffer;
        this.clock = clock;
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
        Instant now = Instant.now(clock);
        String error = exec.getThrowable() == null ? null : String.valueOf(exec.getThrowable().getMessage());
        String thread = Thread.currentThread().getName();
        QueryLogContext context = QueryLogContext.current();
        BackgroundNames.Origin origin = context == null ? BackgroundNames.origin(thread) : null;

        for (QueryInfo query : queries) {
            List<List<ParameterSetOperation>> sets = query.getParametersList();
            if (sets == null || sets.isEmpty()) {
                sets = List.of(List.of());
            }
            for (List<ParameterSetOperation> set : sets) {
                QueryEvent event = new QueryEvent(properties.serviceName(), now, exec.getElapsedTime(),
                        exec.isSuccess(), error, query.getQuery(), params(set),
                        origin == null ? "REQUEST" : origin.source(), origin == null ? null : origin.apiName(),
                        null, null, null, null, null, null, thread);
                if (context == null) {
                    buffer.offer(event);
                } else if (context.events.size() < properties.maxQueriesPerRequest()) {
                    context.events.add(event);
                } else {
                    context.dropped++;
                }
            }
        }
    }

    /** The values set with setXxx(index, value), in index order. setNull gives null. */
    List<QueryEvent.Param> params(List<ParameterSetOperation> operations) {
        Map<Integer, QueryEvent.Param> byIndex = new TreeMap<>();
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

    QueryEvent.Param toParam(Object value) {
        if (value == null) {
            return new QueryEvent.Param("null", null);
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
        return new QueryEvent.Param(type, text);
    }
}
