package com.devteria.log_service.search;

import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devteria.log_service.dto.PageDTO;
import com.devteria.log_service.entity.QueryLog;
import com.devteria.log_service.error.AppException;
import com.devteria.log_service.error.ErrorCode;
import com.devteria.log_service.repository.QueryLogRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
@Transactional(readOnly = true)
public class QueryLogSearchService {
    static final int MAX_PAGE_SIZE = 200;

    private final QueryLogRepository repository;
    private final ObjectMapper objectMapper;

    public QueryLogSearchService(QueryLogRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    /** Newest first. */
    public PageDTO<QueryLogDTOs.Summary> search(QueryLogFilter filter, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("id")));
        return PageDTO.of(repository.findAll(QueryLogSpecs.of(filter), pageable), QueryLogDTOs.Summary::of);
    }

    public QueryLogDTOs.Detail get(long id) {
        QueryLog q = repository.findById(id).orElseThrow(() -> new AppException(ErrorCode.QUERY_LOG_NOT_FOUND));
        return new QueryLogDTOs.Detail(QueryLogDTOs.Summary.of(q), q.getThread(), q.getPrettySql(), q.getRawSql(),
                params(q.getParamsJson()));
    }

    public QueryLogDTOs.Facets facets() {
        List<QueryLogDTOs.Api> apis = repository.apis().stream()
                .map(r -> new QueryLogDTOs.Api((String) r[0], (String) r[1], (String) r[2], (String) r[3]))
                .toList();
        TreeSet<String> tables = new TreeSet<>();
        repository.tableLists().forEach(joined -> tables.addAll(QueryLogDTOs.splitTables(joined)));
        return new QueryLogDTOs.Facets(repository.services(), apis, List.copyOf(tables),
                List.of("SELECT", "INSERT", "UPDATE", "DELETE", "OTHER"),
                List.of("REQUEST", "JOB", "STARTUP", "BACKGROUND"));
    }

    private List<Map<String, Object>> params(String json) {
        if (json == null) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }
}
