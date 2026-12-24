package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppBackupProperties;
import com.devteria.identity_service.dto.response.BackupDTO;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * AD-13: database backups with mysqldump (MySQL only), into app.backup.directory. The password goes to mysqldump in
 * the MYSQL_PWD environment variable, not on the command line. The Admin makes and downloads them; a nightly job makes
 * one too, and only the newest app.backup.keep files are kept.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BackupService {
    static final Pattern NAME = Pattern.compile("backup-\\d{8}-\\d{6}\\.sql");
    static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final AppBackupProperties properties;
    private final AuditService auditService;
    private final Clock clock;

    @Value("${spring.datasource.url:}")
    private String url;
    @Value("${spring.datasource.username:}")
    private String username;
    @Value("${spring.datasource.password:}")
    private String password;

    @PreAuthorize("hasRole('ADMIN')")
    public List<BackupDTO> list() {
        Path dir = directory();
        if (!Files.isDirectory(dir)) return List.of();
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(p -> NAME.matcher(p.getFileName().toString()).matches())
                    .map(BackupService::toDto)
                    .sorted(Comparator.comparing(BackupDTO::name).reversed())
                    .toList();
        } catch (IOException e) {
            throw new AppException(ErrorCode.BACKUP_FAILED, "Không đọc được thư mục sao lưu: " + e.getMessage());
        }
    }

    @PreAuthorize("hasRole('ADMIN')")
    public BackupDTO create() {
        BackupDTO backup = run();
        auditService.record(AuditAction.CREATE, "backups", backup.name(), null,
                Map.of("name", backup.name(), "size", backup.size()));
        return backup;
    }

    /** The file to download; only names this service makes are accepted. */
    @PreAuthorize("hasRole('ADMIN')")
    public Path file(String name) {
        if (name == null || !NAME.matcher(name).matches()) {
            throw new AppException(ErrorCode.BACKUP_NOT_FOUND);
        }
        Path file = directory().resolve(name);
        if (!Files.isRegularFile(file)) throw new AppException(ErrorCode.BACKUP_NOT_FOUND);
        return file;
    }

    /** The nightly job (no user). */
    public BackupDTO run() {
        Database db = database();
        Path dir = directory();
        String name = "backup-" + LocalDateTime.now(clock).format(STAMP) + ".sql";
        Path target = dir.resolve(name);
        Path partial = dir.resolve(name + ".part");
        try {
            Files.createDirectories(dir);
            List<String> command = new ArrayList<>(List.of(properties.mysqldump(), "--host=" + db.host(), "--port=" + db.port(),
                    "--user=" + username, "--single-transaction", "--routines", "--triggers", "--no-tablespaces",
                    "--default-character-set=utf8mb4", "--result-file=" + partial,
                    "--databases", db.name()));
            command.addAll(properties.alsoDatabases());
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.environment().put("MYSQL_PWD", password == null ? "" : password);
            pb.redirectErrorStream(true);
            Process process = pb.start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            if (!process.waitFor(10, TimeUnit.MINUTES)) {
                process.destroyForcibly();
                throw new AppException(ErrorCode.BACKUP_FAILED, "Sao lưu quá 10 phút, đã dừng");
            }
            if (process.exitValue() != 0) {
                Files.deleteIfExists(partial);
                throw new AppException(ErrorCode.BACKUP_FAILED, "mysqldump lỗi: " + output);
            }
            Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new AppException(ErrorCode.BACKUP_FAILED,
                    "Không chạy được mysqldump (" + properties.mysqldump() + "): " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AppException(ErrorCode.BACKUP_FAILED, "Sao lưu bị gián đoạn");
        }
        prune(dir);
        log.info("Backup written: {}", target.toAbsolutePath());
        return toDto(target);
    }

    private void prune(Path dir) {
        try (Stream<Path> files = Files.list(dir)) {
            List<Path> old = files.filter(p -> NAME.matcher(p.getFileName().toString()).matches())
                    .sorted(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed())
                    .skip(Math.max(1, properties.keep()))
                    .toList();
            for (Path p : old) Files.deleteIfExists(p);
        } catch (IOException e) {
            log.warn("Could not prune old backups: {}", e.getMessage());
        }
    }

    private Path directory() {
        return Paths.get(properties.directory()).toAbsolutePath().normalize();
    }

    record Database(String host, int port, String name) {
    }

    /** jdbc:mysql://host:port/name?... */
    Database database() {
        if (url == null || !url.startsWith("jdbc:mysql:")) {
            throw new AppException(ErrorCode.BACKUP_FAILED, "Chỉ sao lưu được cơ sở dữ liệu MySQL");
        }
        URI uri = URI.create(url.substring("jdbc:".length()));
        String name = uri.getPath() == null ? "" : uri.getPath().replaceFirst("^/", "");
        return new Database(uri.getHost() == null ? "localhost" : uri.getHost(),
                uri.getPort() > 0 ? uri.getPort() : 3306, name);
    }

    private static BackupDTO toDto(Path p) {
        try {
            return new BackupDTO(p.getFileName().toString(), Files.size(p), Files.getLastModifiedTime(p).toInstant());
        } catch (IOException e) {
            return new BackupDTO(p.getFileName().toString(), 0, null);
        }
    }
}
