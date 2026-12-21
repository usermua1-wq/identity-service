package com.devteria.log_service.search;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import com.devteria.log_service.entity.QueryLog;

import jakarta.persistence.criteria.Predicate;

/** Builds the WHERE clause of a search from the filters that are set. */
final class QueryLogSpecs {
    private QueryLogSpecs() {
    }

    static Specification<QueryLog> of(QueryLogFilter f) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (f.from() != null) {
                where.add(cb.greaterThanOrEqualTo(root.get("occurredAt"), f.from()));
            }
            if (f.to() != null) {
                where.add(cb.lessThan(root.get("occurredAt"), f.to()));
            }
            if (has(f.service())) {
                where.add(cb.equal(root.get("service"), f.service().trim()));
            }
            if (has(f.api())) {
                String api = f.api().trim();
                // exact name, or a prefix ending at a dot: "admin.classes" matches admin.classes.list, not admin.classesX
                where.add(cb.or(cb.equal(root.get("apiName"), api),
                        cb.like(root.get("apiName"), escape(api) + ".%", '\\')));
            }
            if (has(f.httpMethod())) {
                where.add(cb.equal(root.get("httpMethod"), f.httpMethod().trim().toUpperCase(Locale.ROOT)));
            }
            if (has(f.path())) {
                String like = "%" + escape(f.path().trim()) + "%";
                where.add(cb.or(cb.like(root.get("path"), like, '\\'), cb.like(root.get("pathPattern"), like, '\\')));
            }
            if (has(f.statementType())) {
                where.add(cb.equal(root.get("statementType"), f.statementType().trim().toUpperCase(Locale.ROOT)));
            }
            if (has(f.table())) {
                String table = f.table().trim().toLowerCase(Locale.ROOT);
                where.add(cb.like(root.get("tables"), "%," + escape(table) + ",%", '\\'));
            }
            if (has(f.username())) {
                where.add(cb.equal(root.get("username"), f.username().trim()));
            }
            if (has(f.requestId())) {
                where.add(cb.equal(root.get("requestId"), f.requestId().trim()));
            }
            if (has(f.source())) {
                where.add(cb.equal(root.get("source"), f.source().trim().toUpperCase(Locale.ROOT)));
            }
            if (f.minDurationMs() != null) {
                where.add(cb.greaterThanOrEqualTo(root.get("durationMs"), f.minDurationMs()));
            }
            if (f.success() != null) {
                where.add(cb.equal(root.get("success"), f.success()));
            }
            if (has(f.text())) {
                String like = "%" + escape(f.text().trim().toLowerCase(Locale.ROOT)) + "%";
                where.add(cb.like(cb.lower(root.get("rawSql")), like, '\\'));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
    }

    private static boolean has(String s) {
        return s != null && !s.isBlank();
    }

    /** Escapes LIKE wildcards so user text is matched literally. */
    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
