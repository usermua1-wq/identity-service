package com.devteria.log_service.ingest;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.StringJoiner;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devteria.log_service.entity.RequestLog;
import com.devteria.log_service.naming.ApiNames;
import com.devteria.log_service.repository.RequestLogRepository;
import com.devteria.log_service.sql.SqlFormatter;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Turns each incoming request, with all its queries, into one stored, searchable row. */
@Service
public class IngestService {
    /** Fits MySQL mediumtext (16 MB) even with 4-byte characters. */
    private static final int MAX_TEXT = 4_000_000;

    private final RequestLogRepository repository;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final QueryRenderer renderer;

    public IngestService(RequestLogRepository repository, ObjectMapper objectMapper, Clock clock,
            QueryRenderer renderer) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.renderer = renderer;
    }

    @Transactional
    public int ingest(List<RequestEvent> events) {
        List<RequestLog> rows = new ArrayList<>(events.size());
        for (RequestEvent event : events) {
            if (event != null && event.queries() != null && !event.queries().isEmpty()) {
                rows.add(toEntity(event));
            }
        }
        repository.saveAll(rows);
        return rows.size();
    }

    private RequestLog toEntity(RequestEvent e) {
        List<StoredQuery> stored = new ArrayList<>();
        Set<String> types = new LinkedHashSet<>();
        Set<String> tables = new LinkedHashSet<>();
        StringJoiner text = new StringJoiner(";\n\n");
        long duration = 0;
        boolean success = true;
        String error = null;
        for (RequestEvent.Query q : e.queries()) {
            if (q == null || q.sql() == null) {
                continue;
            }
            List<RequestEvent.Param> params = q.params() == null ? List.of() : q.params();
            SqlFormatter.Result formatted = renderer.format(q.sql(), params);
            stored.add(new StoredQuery(q.sql(), params(params, formatted.paramNames()), Math.max(0, q.durationMs()),
                    q.success(), q.error()));
            types.add(formatted.statementType());
            tables.addAll(formatted.tables());
            text.add(formatted.pretty());
            duration += Math.max(0, q.durationMs());
            if (!q.success() && success) {
                success = false;
                error = q.error();
            }
        }

        RequestLog log = new RequestLog();
        log.setOccurredAt(e.occurredAt() != null ? e.occurredAt() : Instant.now(clock));
        log.setService(cut(e.service() == null || e.service().isBlank() ? "unknown" : e.service(), 64));
        log.setHttpMethod(cut(e.httpMethod(), 10));
        log.setPath(cut(e.path(), 500));
        log.setPathPattern(cut(e.pathPattern(), 300));
        log.setApiName(cut(ApiNames.of(e.httpMethod(), e.pathPattern(), e.path()), 200));
        log.setHttpStatus(e.httpStatus());
        log.setRequestId(cut(e.requestId(), 64));
        log.setUsername(cut(e.username(), 100));
        log.setQueryCount(stored.size() + Math.max(0, e.omitted()));
        log.setStatementTypes(joined(types, 100));
        log.setTables(joined(tables, 2000));
        log.setDurationMs(duration);
        log.setSuccess(success);
        log.setError(cut(error, 1000));
        log.setSqlText(cut(text.toString(), MAX_TEXT));
        log.setQueriesJson(json(stored));
        return log;
    }

    private List<StoredQuery.Param> params(List<RequestEvent.Param> params, List<String> names) {
        List<StoredQuery.Param> out = new ArrayList<>();
        for (int i = 0; i < params.size(); i++) {
            RequestEvent.Param p = params.get(i);
            String name = i < names.size() ? names.get(i) : "param" + (i + 1);
            String value = p == null ? null : renderer.masked(name) ? ParamLiterals.MASK : p.value();
            out.add(new StoredQuery.Param(i + 1, name, p == null ? null : p.type(), value));
        }
        return out;
    }

    private String json(List<StoredQuery> queries) {
        try {
            return objectMapper.writeValueAsString(queries);
        } catch (JsonProcessingException ex) {
            return "[]";
        }
    }

    /** ",a,b," or null when empty. */
    private static String joined(Set<String> values, int max) {
        return values.isEmpty() ? null : cut("," + String.join(",", values) + ",", max);
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
