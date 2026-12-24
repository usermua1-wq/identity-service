package com.devteria.finance_service.controller;

import com.devteria.finance_service.dto.response.ApiResponse;
import com.devteria.finance_service.dto.response.DebtReportDTO;
import com.devteria.finance_service.dto.response.RevenueReportDTO;
import com.devteria.finance_service.service.InvoiceService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;

/** For our own services, with the shared key (AccessInterceptor). The gateway never routes these paths. */
@RestController
@RequestMapping("/internal")
@RequiredArgsConstructor
public class InternalFinanceController {
    private final InvoiceService invoiceService;

    /** For report-service (AD-12). */
    @GetMapping("/revenue")
    ApiResponse<RevenueReportDTO> revenue(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ok(invoiceService.revenue(month));
    }

    /** For report-service (AD-12). */
    @GetMapping("/debts")
    ApiResponse<DebtReportDTO> debts(@RequestParam(required = false) String period,
                                     @RequestParam(required = false) String classId) {
        return ok(invoiceService.debts(period, classId));
    }

    /** For the identity service: who gets an announcement to families in debt (AD-11). */
    @GetMapping("/students-owing")
    ApiResponse<List<String>> studentsOwing() {
        return ok(invoiceService.studentIdsOwing());
    }

    private static <T> ApiResponse<T> ok(T result) {
        return ApiResponse.<T>builder().result(result).build();
    }
}
