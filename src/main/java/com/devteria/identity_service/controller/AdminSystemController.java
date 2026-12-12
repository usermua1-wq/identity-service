package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.request.SettingsRequest;
import com.devteria.identity_service.dto.response.*;
import com.devteria.identity_service.service.BackupService;
import com.devteria.identity_service.service.ExcelExportService;
import com.devteria.identity_service.service.ReportService;
import com.devteria.identity_service.service.SettingsService;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** Phase 6 for the Admin: settings and backups (AD-13), the new reports and Excel export (AD-12). */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminSystemController {
    static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    SettingsService settingsService;
    ReportService reportService;
    ExcelExportService excelExportService;
    BackupService backupService;

    @GetMapping("/settings")
    ApiResponse<List<SettingDTO>> settings() {
        return ok(settingsService.getAll());
    }

    @PutMapping("/settings")
    ApiResponse<List<SettingDTO>> updateSettings(@RequestBody @Valid SettingsRequest request) {
        return ok(settingsService.update(request));
    }

    @GetMapping("/reports/classes")
    ApiResponse<ClassOccupancyReportDTO> classes() {
        return ok(reportService.classes());
    }

    /** month: "yyyy-MM". */
    @GetMapping("/reports/students")
    ApiResponse<StudentFlowReportDTO> students(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ok(reportService.studentFlow(month));
    }

    /** type: classes, students, attendance, revenue, debts, teaching; the same parameters as each report. */
    @GetMapping("/reports/{type}/export")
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

    @GetMapping("/backups")
    ApiResponse<List<BackupDTO>> backups() {
        return ok(backupService.list());
    }

    @PostMapping("/backups")
    ApiResponse<BackupDTO> backup() {
        return ok(backupService.create());
    }

    @GetMapping("/backups/{name}")
    ResponseEntity<Resource> download(@PathVariable String name) {
        Path file = backupService.file(name);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(name).build().toString())
                .body(new FileSystemResource(file));
    }

    private static <T> ApiResponse<T> ok(T result) {
        return ApiResponse.<T>builder().result(result).build();
    }
}
