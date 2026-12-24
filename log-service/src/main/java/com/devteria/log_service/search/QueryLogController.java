package com.devteria.log_service.search;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.devteria.log_service.dto.ApiResponse;
import com.devteria.log_service.dto.PageDTO;
import com.devteria.log_service.storage.RequestLog;

/** Search screens (ADMIN only, checked by {@code AdminOnlyInterceptor}). Through the gateway: /api/v1/log/... */
@RestController
public class QueryLogController {
    private final QueryLogSearchService searchService;

    public QueryLogController(QueryLogSearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping("/queries")
    ApiResponse<PageDTO<RequestLog>> search(QueryLogFilter filter,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return ApiResponse.ok(searchService.search(filter, page, size));
    }

    @GetMapping("/queries/{id}")
    ApiResponse<QueryLogDTOs.Detail> get(@PathVariable long id) {
        return ApiResponse.ok(searchService.get(id));
    }

    @GetMapping("/facets")
    ApiResponse<QueryLogDTOs.Facets> facets() {
        return ApiResponse.ok(searchService.facets());
    }
}
