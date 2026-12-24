package com.devteria.log_service.search;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.stereotype.Service;

import com.devteria.log_service.dto.PageDTO;
import com.devteria.log_service.error.AppException;
import com.devteria.log_service.error.ErrorCode;
import com.devteria.log_service.ingest.QueryRenderer;
import com.devteria.log_service.sql.SqlFormatter;
import com.devteria.log_service.storage.LogFiles;
import com.devteria.log_service.storage.RequestLog;
import com.devteria.log_service.storage.StoredQuery;

/** Every search reads the log files from the start; {@code app.storage.max-total-size} keeps that quick. */
@Service
public class QueryLogSearchService {
    static final int MAX_PAGE_SIZE = 200;

    private static final Comparator<RequestLog> OLDEST_FIRST =
            Comparator.comparing(RequestLog::occurredAt).thenComparing(RequestLog::id);

    private final LogFiles files;
    private final QueryRenderer renderer;

    public QueryLogSearchService(LogFiles files, QueryRenderer renderer) {
        this.files = files;
        this.renderer = renderer;
    }

    /** Newest first. Keeps in memory only the rows up to the page asked for. */
    public PageDTO<RequestLog> search(QueryLogFilter filter, int page, int size) {
        int pageNumber = Math.max(page, 0);
        int pageSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        long skip = (long) pageNumber * pageSize;
        var matcher = new QueryLogMatcher(filter);
        var newest = new PriorityQueue<RequestLog>(OLDEST_FIRST);
        long[] total = {0};
        files.scan(filter.from(), entry -> {
            if (matcher.test(entry)) {
                total[0]++;
                newest.add(entry.info());
                if (newest.size() > skip + pageSize) {
                    newest.poll();
                }
            }
            return true;
        });
        List<RequestLog> rows = newest.stream().sorted(OLDEST_FIRST.reversed()).skip(skip).toList();
        return PageDTO.of(rows, pageNumber, pageSize, total[0]);
    }

    public QueryLogDTOs.Detail get(long id) {
        LogFiles.Entry[] found = {null};
        files.scan(null, entry -> {
            if (entry.info().id() == id) {
                found[0] = entry;
            }
            return found[0] == null;
        });
        if (found[0] == null) {
            throw new AppException(ErrorCode.QUERY_LOG_NOT_FOUND);
        }
        List<QueryLogDTOs.Query> queries = new ArrayList<>();
        for (StoredQuery q : files.queries(found[0])) {
            SqlFormatter.Result formatted = renderer.format(q);
            queries.add(new QueryLogDTOs.Query(queries.size() + 1, formatted.statementType(), formatted.tables(),
                    q.durationMs(), q.success(), q.error(), formatted.pretty(), q.sql(), q.params()));
        }
        return new QueryLogDTOs.Detail(found[0].info(), queries);
    }

    public QueryLogDTOs.Facets facets() {
        Set<String> services = new TreeSet<>();
        Set<String> tables = new TreeSet<>();
        Set<QueryLogDTOs.Api> apis = new LinkedHashSet<>();
        files.scan(null, entry -> {
            RequestLog r = entry.info();
            services.add(r.service());
            tables.addAll(r.tables());
            if (r.apiName() != null) {
                apis.add(new QueryLogDTOs.Api(r.service(), r.apiName(), r.httpMethod(), r.pathPattern()));
            }
            return true;
        });
        return new QueryLogDTOs.Facets(List.copyOf(services),
                apis.stream().sorted(Comparator.comparing(QueryLogDTOs.Api::apiName)).toList(), List.copyOf(tables),
                List.of("SELECT", "INSERT", "UPDATE", "DELETE", "OTHER"));
    }
}
