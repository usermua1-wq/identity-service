package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.internal.BillingData;
import com.devteria.identity_service.dto.response.ApiResponse;
import com.devteria.identity_service.service.BillingDataService;
import com.devteria.identity_service.service.BillingEventService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.Map;

/** For finance-service only, with the service key (InternalApiConfig). */
@RestController
@RequestMapping("/internal/billing")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class InternalBillingController {
    BillingDataService billingDataService;
    BillingEventService billingEventService;

    @GetMapping("/directory")
    ApiResponse<BillingData.Directory> directory() {
        return ok(billingDataService.directory());
    }

    @GetMapping("/settings")
    ApiResponse<BillingData.Settings> settings() {
        return ok(billingDataService.settings());
    }

    /** POST: it also makes the month's sessions that don't exist yet. */
    @PostMapping("/months/{month}/prepare")
    ApiResponse<BillingData.BillingMonth> prepare(@PathVariable @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ok(billingDataService.prepare(month));
    }

    @PostMapping("/events")
    ApiResponse<Map<String, Integer>> events(@RequestBody BillingData.Events body) {
        return ok(Map.of("applied", billingEventService.apply(body.events())));
    }

    private static <T> ApiResponse<T> ok(T result) {
        return ApiResponse.<T>builder().result(result).build();
    }
}
