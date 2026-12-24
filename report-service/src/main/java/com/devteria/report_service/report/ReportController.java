package com.devteria.report_service.report;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.devteria.report_service.dto.*;

/** AD-12, under /report. Admin only (AdminOnlyInterceptor). month is "yyyy-MM". */
@RestController
public class ReportController {
    static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ReportService reportService;
    private final ExcelExportService excelExportService;

    public ReportController(ReportService reportService, ExcelExportService excelExportService) {
        this.reportService = reportService;
        this.excelExportService = excelExportService;
    }

    @GetMapping("/classes")
    ApiResponse<ClassOccupancyReportDTO> classes() {
        return ApiResponse.ok(reportService.classes());
    }

    @GetMapping("/students")
    ApiResponse<StudentFlowReportDTO> students(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ApiResponse.ok(reportService.studentFlow(month));
    }

    @GetMapping("/attendance")
    ApiResponse<AttendanceReportDTO> attendance(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String classId) {
        return ApiResponse.ok(reportService.attendance(from, to, classId));
    }

    @GetMapping("/teaching")
    ApiResponse<TeachingReportDTO> teaching(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ApiResponse.ok(reportService.teaching(month));
    }

    @GetMapping("/revenue")
    ApiResponse<RevenueReportDTO> revenue(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ApiResponse.ok(reportService.revenue(month));
    }

    /** type: classes, students, attendance, revenue, debts, teaching; the same parameters as each report. */
    @GetMapping("/{type}/export")
    ResponseEntity<byte[]> export(@PathVariable String type,
                                  @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                  @RequestParam(required = false) String classId) {
        ExcelExportService.ExcelFile file = excelExportService.export(type, month, from, to, classId);
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
                .body(file.content());
    }
}
