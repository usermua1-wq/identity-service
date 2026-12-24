package com.devteria.log_service.storage;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.devteria.log_service.config.AppLogProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * The log itself: text files {@code queries-<day>-<number>.txt} in {@code app.storage.directory}. One record:
 *
 * <pre>
 * === 2026-12-24 10:15:00.123 | GET /admin/classes | 200 | admin.classes.list | admin | queries: 1, 3 ms
 * &#64;info {"id":…}                 RequestLog as JSON
 *     SELECT                       every statement as shown on screen, always indented
 *     …
 * &#64;queries [{"sql":…}]           StoredQuery list as JSON
 * </pre>
 *
 * Only lines the service writes itself start in the first column, so text inside a value can't pose as a record.
 */
@Component
public class LogFiles {
    private static final Logger log = LoggerFactory.getLogger(LogFiles.class);

    private static final String TITLE = "=== ";
    private static final String INFO = "@info ";
    private static final String QUERIES = "@queries ";
    private static final String INDENT = "    ";
    private static final Pattern NAME = Pattern.compile("queries-\\d{4}-\\d{2}-\\d{2}-\\d{4}\\.txt");
    private static final Pattern LINE_BREAK = Pattern.compile("\r\n|\r|\n");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    private final Path directory;
    private final AppLogProperties.Storage storage;
    private final Duration keep;
    private final ObjectMapper json;
    private final Clock clock;
    private long lastId;

    public LogFiles(AppLogProperties properties, ObjectMapper json, Clock clock) {
        this.storage = properties.storage();
        this.keep = Duration.ofDays(properties.retention().days());
        this.json = json;
        this.clock = clock;
        this.directory = resolve(storage.directory());
        try {
            Files.createDirectories(directory);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create the log directory " + directory, e);
        }
        log.info("Query logs are written to {}", directory);
    }

    /** A relative folder belongs to log-service/, also when the app is started from the repo root (IntelliJ). */
    private static Path resolve(String configured) {
        Path path = Path.of(configured);
        if (!path.isAbsolute() && Files.exists(Path.of("log-service", "pom.xml"))) {
            path = Path.of("log-service").resolve(path);
        }
        return path.toAbsolutePath().normalize();
    }

    // ---- writing ----

    /** A record to write; its id is given here. */
    public record NewEntry(RequestLog info, List<String> prettySql, List<StoredQuery> queries) {
    }

    public synchronized void append(List<NewEntry> entries) {
        if (entries.isEmpty()) {
            return;
        }
        StringBuilder text = new StringBuilder();
        for (NewEntry entry : entries) {
            write(text, entry);
        }
        try (FileChannel channel = FileChannel.open(currentFile(), StandardOpenOption.CREATE, StandardOpenOption.READ,
                StandardOpenOption.WRITE)) {
            channel.position(channel.size());
            if (!endsWithNewLine(channel)) {
                text.insert(0, '\n'); // the last write was cut off (crash, full disk): keep the new record apart
            }
            ByteBuffer bytes = StandardCharsets.UTF_8.encode(text.toString());
            while (bytes.hasRemaining()) {
                channel.write(bytes);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write the query log", e);
        }
    }

    private void write(StringBuilder out, NewEntry entry) {
        // Increasing, unique across restarts without reading old files, and still an exact number in JavaScript.
        lastId = Math.max(lastId + 1, clock.millis() * 1000);
        RequestLog info = entry.info().withId(lastId);
        String title = Stream.of(TIME.format(info.occurredAt().atZone(clock.getZone())),
                        text(info.httpMethod()) + " " + text(info.path()), text(info.httpStatus()),
                        text(info.apiName()), text(info.username()),
                        "queries: " + info.queryCount() + ", " + info.durationMs() + " ms" + (info.success() ? "" : ", FAILED"))
                .collect(Collectors.joining(" | "));
        out.append(TITLE).append(title.replaceAll("\\p{Cntrl}", " ")).append('\n');
        out.append(INFO).append(toJson(info)).append('\n');
        for (String line : LINE_BREAK.split(String.join("\n;\n\n", entry.prettySql()), -1)) {
            out.append(INDENT).append(line).append('\n');
        }
        out.append(QUERIES).append(toJson(entry.queries())).append("\n\n");
    }

    private static String text(Object value) {
        return value == null ? "-" : value.toString();
    }

    private static boolean endsWithNewLine(FileChannel channel) throws IOException {
        if (channel.size() == 0) {
            return true;
        }
        ByteBuffer last = ByteBuffer.allocate(1);
        channel.read(last, channel.size() - 1);
        return last.get(0) == '\n';
    }

    /** Today's newest file, or the next one when it is full or the day is new. */
    private Path currentFile() throws IOException {
        String prefix = "queries-" + LocalDate.now(clock) + "-";
        LogFile newest = files().stream().filter(f -> f.name().startsWith(prefix)).findFirst().orElse(null);
        if (newest != null && newest.size() < storage.maxFileSize().toBytes()) {
            return newest.path();
        }
        purge(); // the total can only pass its limit by adding files
        int number = newest == null ? 1 : Integer.parseInt(newest.name().substring(prefix.length(), prefix.length() + 4)) + 1;
        return directory.resolve(prefix + "%04d.txt".formatted(number));
    }

    // ---- reading ----

    /** A stored record. */
    public record Entry(RequestLog info, List<String> sqlLines, String queriesJson) {
        /** The SQL as shown, every statement. */
        public String sqlText() {
            return String.join("\n", sqlLines);
        }
    }

    /**
     * Hands every record to the visitor, newest file first, until it answers false.
     *
     * @param from files last written before this are skipped; null reads them all
     */
    public void scan(Instant from, Predicate<Entry> visitor) {
        try {
            for (LogFile file : files()) {
                if (from != null && file.lastWritten().isBefore(from)) {
                    continue;
                }
                if (!scan(file, visitor)) {
                    return;
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read the query log", e);
        }
    }

    private boolean scan(LogFile file, Predicate<Entry> visitor) throws IOException {
        try (InputStream in = Files.newInputStream(file.path());
                BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8), 1 << 16)) {
            RequestLog info = null;
            List<String> sql = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith(INDENT)) {
                    sql.add(line.substring(INDENT.length()));
                } else if (line.startsWith(TITLE)) {
                    info = null;
                    sql = new ArrayList<>();
                } else if (line.startsWith(INFO)) {
                    info = info(line.substring(INFO.length()));
                } else if (line.startsWith(QUERIES) && info != null) {
                    // A line still being written, or cut off by a crash, has no closing bracket.
                    if (line.endsWith("]") && !visitor.test(new Entry(info, sql, line.substring(QUERIES.length())))) {
                        return false;
                    }
                    info = null;
                }
            }
        } catch (NoSuchFileException e) {
            log.debug("{} was deleted while searching", file.path());
        }
        return true;
    }

    /** Null for a line that can't be read (cut off by a crash, or edited by hand): that record is skipped. */
    private RequestLog info(String line) {
        try {
            RequestLog info = json.readValue(line, RequestLog.class);
            return info.occurredAt() == null ? null : info;
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    public List<StoredQuery> queries(Entry entry) {
        try {
            return json.readValue(entry.queriesJson(), new TypeReference<>() {
            });
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Unreadable @queries line of record " + entry.info().id(), e);
        }
    }

    private String toJson(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- cleaning ----

    /**
     * Deletes the files last written more than {@code app.retention.days} ago, then the oldest ones until all files
     * together fit {@code app.storage.max-total-size}. The size limit never deletes the newest file.
     *
     * @return files deleted
     */
    public synchronized int purge() throws IOException {
        Instant cutoff = clock.instant().minus(keep);
        long total = 0;
        int deleted = 0;
        boolean newest = true;
        for (LogFile file : files()) { // newest first
            total += file.size();
            boolean tooMuch = !newest && total > storage.maxTotalSize().toBytes();
            newest = false;
            if (tooMuch || file.lastWritten().isBefore(cutoff)) {
                Files.deleteIfExists(file.path());
                deleted++;
            }
        }
        if (deleted > 0) {
            log.info("Deleted {} old query log files", deleted);
        }
        return deleted;
    }

    private record LogFile(Path path, long size, Instant lastWritten) {
        String name() {
            return path.getFileName().toString();
        }
    }

    /** Newest first. Other files in the folder are left alone. */
    private List<LogFile> files() throws IOException {
        Files.createDirectories(directory); // someone may have deleted the folder by hand
        List<Path> paths;
        try (Stream<Path> list = Files.list(directory)) {
            paths = list.filter(p -> NAME.matcher(p.getFileName().toString()).matches()).toList();
        }
        List<LogFile> files = new ArrayList<>();
        for (Path path : paths) {
            try {
                files.add(new LogFile(path, Files.size(path), Files.getLastModifiedTime(path).toInstant()));
            } catch (NoSuchFileException e) {
                log.debug("{} was just deleted", path);
            }
        }
        files.sort(Comparator.comparing(LogFile::name).reversed());
        return files;
    }
}
