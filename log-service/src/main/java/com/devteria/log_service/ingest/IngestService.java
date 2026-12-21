package com.devteria.log_service.ingest;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devteria.log_service.config.AppLogProperties;
import com.devteria.log_service.entity.QueryLog;
import com.devteria.log_service.naming.ApiNames;
import com.devteria.log_service.repository.QueryLogRepository;
import com.devteria.log_service.sql.SqlFormatter;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Turns incoming events into stored, formatted, searchable rows. */
@Service
public class IngestService {
    private final QueryLogRepository repository;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final Set<String> maskedNames;
    private final int maxValueLength;

    public IngestService(QueryLogRepository repository, ObjectMapper objectMapper, Clock clock,
            AppLogProperties properties) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.maskedNames = properties.format().maskedParams().stream()
                .map(s -> s.toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
        this.maxValueLength = properties.format().maxValueLength();
    }

    @Transactional
    public int ingest(List<QueryEvent> events) {
        List<QueryLog> rows = new ArrayList<>(events.size());
        for (QueryEvent event : events) {
            if (event != null && event.sql() != null && !event.sql().isBlank()) {
                rows.add(toEntity(event));
            }
        }
        repository.saveAll(rows);
        return rows.size();
    }

    QueryLog toEntity(QueryEvent e) {
        List<QueryEvent.Param> params = e.params() == null ? List.of() : e.params();
        SqlFormatter.Result formatted = SqlFormatter.format(e.sql(), (index, name) ->
                ParamLiterals.literal(index < params.size() ? params.get(index) : null, name, maskedNames,
                        maxValueLength));

        QueryLog log = new QueryLog();
        log.setOccurredAt(e.occurredAt() != null ? e.occurredAt() : Instant.now(clock));
        log.setService(cut(blankToNull(e.service()) != null ? e.service() : "unknown", 64));
        log.setSource(cut(e.source() != null ? e.source().toUpperCase(Locale.ROOT) : "REQUEST", 16));
        log.setHttpMethod(cut(e.httpMethod(), 10));
        log.setPath(cut(e.path(), 500));
        log.setPathPattern(cut(e.pathPattern(), 300));
        String apiName = blankToNull(e.apiName()) != null ? e.apiName()
                : ApiNames.of(e.httpMethod(), e.pathPattern(), e.path());
        log.setApiName(cut(apiName, 200));
        log.setHttpStatus(e.httpStatus());
        log.setRequestId(cut(e.requestId(), 64));
        log.setUsername(cut(e.username(), 100));
        log.setThread(cut(e.thread(), 100));
        log.setStatementType(formatted.statementType());
        log.setTables(formatted.tables().isEmpty() ? null : cut("," + String.join(",", formatted.tables()) + ",", 500));
        log.setDurationMs(Math.max(0, e.durationMs()));
        log.setSuccess(e.success());
        log.setError(cut(e.error(), 1000));
        log.setParamCount(params.size());
        log.setRawSql(e.sql());
        log.setPrettySql(formatted.pretty());
        log.setParamsJson(paramsJson(params, formatted.paramNames()));
        return log;
    }

    private String paramsJson(List<QueryEvent.Param> params, List<String> names) {
        if (params.isEmpty()) {
            return null;
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (int i = 0; i < params.size(); i++) {
            QueryEvent.Param p = params.get(i);
            String name = i < names.size() ? names.get(i) : "param" + (i + 1);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("index", i + 1);
            row.put("name", name);
            row.put("type", p == null ? null : p.type());
            row.put("value", p == null ? null
                    : ParamLiterals.masked(name, maskedNames) ? ParamLiterals.MASK : p.value());
            out.add(row);
        }
        try {
            return objectMapper.writeValueAsString(out);
        } catch (JsonProcessingException ex) {
            return null;
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
