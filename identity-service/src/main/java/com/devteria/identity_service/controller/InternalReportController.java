package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.internal.ReportData;
import com.devteria.identity_service.dto.response.ApiResponse;
import com.devteria.identity_service.dto.response.DebtReportDTO;
import com.devteria.identity_service.dto.response.RevenueReportDTO;
import com.devteria.identity_service.service.InvoiceService;
import com.devteria.identity_service.service.ReportDataService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** For report-service only, with the service key (InternalApiConfig). */
@RestController
@RequestMapping("/internal")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class InternalReportController {
    ReportDataService reportDataService;
    InvoiceService invoiceService;

    @GetMapping("/reports/attendance")
    ApiResponse<List<ReportData.AttendanceRow>> attendance(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String classId) {
        return ok(reportDataService.attendance(from, to, classId));
    }

    @GetMapping("/reports/classes")
    ApiResponse<List<ReportData.ClassRow>> classes() {
        return ok(reportDataService.classes());
    }

    @GetMapping("/reports/enrollments")
    ApiResponse<List<ReportData.EnrollmentRow>> enrollments() {
        return ok(reportDataService.enrollments());
    }

    @GetMapping("/reports/teaching")
    ApiResponse<List<ReportData.TeacherRow>> teaching(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ok(reportDataService.teaching(month));
    }

    @GetMapping("/finance/revenue")
    ApiResponse<RevenueReportDTO> revenue(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ok(invoiceService.revenue(month));
    }

    @GetMapping("/finance/debts")
    ApiResponse<DebtReportDTO> debts(@RequestParam(required = false) String period,
                                     @RequestParam(required = false) String classId) {
        return ok(invoiceService.debts(period, classId));
    }

    private static <T> ApiResponse<T> ok(T result) {
        return ApiResponse.<T>builder().result(result).build();
    }
}
