package com.devteria.log_service.search;

import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import com.devteria.log_service.storage.LogFiles;
import com.devteria.log_service.storage.RequestLog;

/** Checks a record against the filters that are set. Text is compared without case or Vietnamese accents. */
final class QueryLogMatcher implements Predicate<LogFiles.Entry> {
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");

    private final QueryLogFilter f;
    private final String service;
    private final String api;
    private final String httpMethod;
    private final String path;
    private final String statementType;
    private final String table;
    private final String username;
    private final String requestId;
    private final String text;

    QueryLogMatcher(QueryLogFilter filter) {
        f = filter;
        service = fold(filter.service());
        api = fold(filter.api());
        httpMethod = fold(filter.httpMethod());
        path = fold(filter.path());
        statementType = fold(filter.statementType());
        table = fold(filter.table());
        username = fold(filter.username());
        requestId = fold(filter.requestId());
        text = fold(filter.text());
    }

    @Override
    public boolean test(LogFiles.Entry entry) {
        RequestLog r = entry.info();
        return (f.from() == null || !r.occurredAt().isBefore(f.from()))
                && (f.to() == null || r.occurredAt().isBefore(f.to()))
                && (f.minDurationMs() == null || r.durationMs() >= f.minDurationMs())
                && (f.success() == null || r.success() == f.success())
                && same(service, r.service())
                // exact name, or a prefix ending at a dot: "admin.classes" matches admin.classes.list, not admin.classesX
                && (same(api, r.apiName()) || (fold(r.apiName()) + ".").startsWith(api + "."))
                && same(httpMethod, r.httpMethod())
                && same(username, r.username())
                && same(requestId, r.requestId())
                && (path.isEmpty() || fold(r.path()).contains(path) || fold(r.pathPattern()).contains(path))
                && (statementType.isEmpty() || r.statementTypes().stream().anyMatch(t -> same(statementType, t)))
                && (table.isEmpty() || r.tables().stream().anyMatch(t -> same(table, t)))
                && (text.isEmpty() || fold(entry.sqlText()).contains(text));
    }

    /** An empty filter matches everything. */
    private static boolean same(String wanted, String value) {
        return wanted.isEmpty() || wanted.equals(fold(value));
    }

    /** Trimmed, lower case, without accents (đ → d); "" for null. */
    static String fold(String s) {
        if (s == null) {
            return "";
        }
        String lower = s.strip().toLowerCase(Locale.ROOT);
        if (lower.chars().allMatch(c -> c < 128)) {
            return lower;
        }
        return MARKS.matcher(Normalizer.normalize(lower, Normalizer.Form.NFD)).replaceAll("").replace('đ', 'd');
    }
}
