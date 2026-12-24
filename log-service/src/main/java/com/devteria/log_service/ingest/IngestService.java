package com.devteria.log_service.ingest;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.devteria.log_service.naming.ApiNames;
import com.devteria.log_service.sql.SqlFormatter;
import com.devteria.log_service.storage.LogFiles;
import com.devteria.log_service.storage.RequestLog;
import com.devteria.log_service.storage.StoredQuery;

/** Turns each incoming request, with all its queries, into one searchable record of the log files. */
@Service
public class IngestService {
    private final LogFiles files;
    private final Clock clock;
    private final QueryRenderer renderer;

    public IngestService(LogFiles files, Clock clock, QueryRenderer renderer) {
        this.files = files;
        this.clock = clock;
        this.renderer = renderer;
    }

    public int ingest(List<RequestEvent> events) {
        List<LogFiles.NewEntry> entries = new ArrayList<>(events.size());
        for (RequestEvent event : events) {
            if (event != null && event.queries() != null && !event.queries().isEmpty()) {
                entries.add(toEntry(event));
            }
        }
        files.append(entries);
        return entries.size();
    }

    private LogFiles.NewEntry toEntry(RequestEvent e) {
        List<StoredQuery> stored = new ArrayList<>();
        List<String> pretty = new ArrayList<>();
        Set<String> types = new LinkedHashSet<>();
        Set<String> tables = new LinkedHashSet<>();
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
            pretty.add(formatted.pretty());
            types.add(formatted.statementType());
            tables.addAll(formatted.tables());
            duration += Math.max(0, q.durationMs());
            if (!q.success() && success) {
                success = false;
                error = q.error();
            }
        }
        RequestLog info = new RequestLog(0, e.occurredAt() != null ? e.occurredAt() : Instant.now(clock),
                cut(e.service() == null || e.service().isBlank() ? "unknown" : e.service(), 64),
                cut(ApiNames.of(e.httpMethod(), e.pathPattern(), e.path()), 200), cut(e.httpMethod(), 10),
                cut(e.pathPattern(), 300), cut(e.path(), 500), e.httpStatus(), cut(e.requestId(), 64),
                cut(e.username(), 100), stored.size() + Math.max(0, e.omitted()), List.copyOf(types),
                List.copyOf(tables), duration, success, cut(error, 1000));
        return new LogFiles.NewEntry(info, pretty, stored);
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

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
