package com.devteria.log_service.ingest;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import com.devteria.log_service.config.AppLogProperties;
import com.devteria.log_service.dto.ApiResponse;
import com.devteria.log_service.error.AppException;
import com.devteria.log_service.error.ErrorCode;

/**
 * Service-to-service: other services post the user actions they handled, each with its queries. Protected by the shared {@code X-Ingest-Key},
 * not by a user token, and blocked at the API gateway, so only services on the internal network reach it.
 */
@RestController
public class IngestController {
    public static final String KEY_HEADER = "X-Ingest-Key";

    private final IngestService ingestService;
    private final AppLogProperties properties;

    public IngestController(IngestService ingestService, AppLogProperties properties) {
        this.ingestService = ingestService;
        this.properties = properties;
    }

    @PostMapping("/internal/queries")
    ApiResponse<Map<String, Integer>> ingest(@RequestHeader(value = KEY_HEADER, required = false) String key,
            @RequestBody List<RequestEvent> events) {
        if (key == null || !MessageDigest.isEqual(key.getBytes(StandardCharsets.UTF_8),
                properties.ingestKey().getBytes(StandardCharsets.UTF_8))) {
            throw new AppException(ErrorCode.INVALID_INGEST_KEY);
        }
        if (events.size() > properties.ingestMaxBatch()) {
            throw new AppException(ErrorCode.BATCH_TOO_LARGE);
        }
        return ApiResponse.ok(Map.of("accepted", ingestService.ingest(events)));
    }
}
