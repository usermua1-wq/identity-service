package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.response.ApiResponse;
import com.devteria.identity_service.dto.response.AuditLogDTO;
import com.devteria.identity_service.dto.response.PageDTO;
import com.devteria.identity_service.service.AuditService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** AD-13: Admin reads the audit log, filtered by user, date and table. */
@RestController
@RequestMapping("/admin/audit-logs")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AuditLogController {
    private static final int MAX_PAGE_SIZE = 100;

    AuditService auditService;

    @GetMapping
    ApiResponse<PageDTO<AuditLogDTO>> search(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String table,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")));
        return ApiResponse.<PageDTO<AuditLogDTO>>builder()
                .result(auditService.search(userId, table, from, to, pageable))
                .build();
    }

    @GetMapping("/tables")
    ApiResponse<List<String>> tables() {
        return ApiResponse.<List<String>>builder()
                .result(auditService.tableNames())
                .build();
    }
}
