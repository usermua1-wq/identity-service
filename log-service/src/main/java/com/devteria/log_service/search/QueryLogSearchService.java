package com.devteria.log_service.search;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devteria.log_service.dto.PageDTO;
import com.devteria.log_service.entity.RequestLog;
import com.devteria.log_service.error.AppException;
import com.devteria.log_service.error.ErrorCode;
import com.devteria.log_service.ingest.QueryRenderer;
import com.devteria.log_service.ingest.StoredQuery;
import com.devteria.log_service.repository.RequestLogRepository;
import com.devteria.log_service.sql.SqlFormatter;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.Selection;

@Service
@Transactional(readOnly = true)
public class QueryLogSearchService {
    static final int MAX_PAGE_SIZE = 200;

    private final RequestLogRepository repository;
    private final EntityManager entityManager;
    private final ObjectMapper objectMapper;
    private final QueryRenderer renderer;

    public QueryLogSearchService(RequestLogRepository repository, EntityManager entityManager,
            ObjectMapper objectMapper, QueryRenderer renderer) {
        this.repository = repository;
        this.entityManager = entityManager;
        this.objectMapper = objectMapper;
        this.renderer = renderer;
    }

    /** Newest first. Reads only the short columns: the SQL of one action can be megabytes. */
    public PageDTO<QueryLogDTOs.Summary> search(QueryLogFilter filter, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        var spec = QueryLogSpecs.of(filter);
        var cb = entityManager.getCriteriaBuilder();
        var query = cb.createQuery(Object[].class);
        var root = query.from(RequestLog.class);
        List<Selection<?>> fields = new ArrayList<>();
        QueryLogDTOs.Summary.FIELDS.forEach(f -> fields.add(root.get(f)));
        query.multiselect(fields).where(spec.toPredicate(root, query, cb))
                .orderBy(cb.desc(root.get("occurredAt")), cb.desc(root.get("id")));
        List<Object[]> rows = entityManager.createQuery(query)
                .setFirstResult((int) pageable.getOffset()).setMaxResults(pageable.getPageSize()).getResultList();
        return PageDTO.of(new PageImpl<>(rows, pageable, repository.count(spec)), QueryLogDTOs.Summary::of);
    }

    public QueryLogDTOs.Detail get(long id) {
        RequestLog r = repository.findById(id).orElseThrow(() -> new AppException(ErrorCode.QUERY_LOG_NOT_FOUND));
        List<QueryLogDTOs.Query> queries = new ArrayList<>();
        for (StoredQuery q : stored(r.getQueriesJson())) {
            SqlFormatter.Result formatted = renderer.format(q);
            queries.add(new QueryLogDTOs.Query(queries.size() + 1, formatted.statementType(), formatted.tables(),
                    q.durationMs(), q.success(), q.error(), formatted.pretty(), q.sql(), q.params()));
        }
        return new QueryLogDTOs.Detail(QueryLogDTOs.Summary.of(r), queries);
    }

    public QueryLogDTOs.Facets facets() {
        List<QueryLogDTOs.Api> apis = repository.apis().stream()
                .map(r -> new QueryLogDTOs.Api((String) r[0], (String) r[1], (String) r[2], (String) r[3]))
                .toList();
        TreeSet<String> tables = new TreeSet<>();
        repository.tableLists().forEach(joined -> tables.addAll(QueryLogDTOs.split(joined)));
        return new QueryLogDTOs.Facets(repository.services(), apis, List.copyOf(tables),
                List.of("SELECT", "INSERT", "UPDATE", "DELETE", "OTHER"));
    }

    private List<StoredQuery> stored(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Unreadable queries_json", e);
        }
    }
}
