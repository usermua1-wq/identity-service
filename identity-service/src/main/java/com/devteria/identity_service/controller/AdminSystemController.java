package com.devteria.identity_service.controller;

import com.devteria.identity_service.dto.request.SettingsRequest;
import com.devteria.identity_service.dto.response.*;
import com.devteria.identity_service.service.BackupService;
import com.devteria.identity_service.service.SettingsService;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Path;
import java.util.List;

/** Phase 6 for the Admin: settings and backups (AD-13). */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminSystemController {
    SettingsService settingsService;
    BackupService backupService;

    @GetMapping("/settings")
    ApiResponse<List<SettingDTO>> settings() {
        return ok(settingsService.getAll());
    }

    @PutMapping("/settings")
    ApiResponse<List<SettingDTO>> updateSettings(@RequestBody @Valid SettingsRequest request) {
        return ok(settingsService.update(request));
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
