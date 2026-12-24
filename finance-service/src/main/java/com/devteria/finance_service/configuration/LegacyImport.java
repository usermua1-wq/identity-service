package com.devteria.finance_service.configuration;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Until 2026-12-24 fee plans, invoices and payments were in the identity service's database. The first start copies
 * them from there (same MySQL server; the old tables are only read, and stay), compares every count and sum, and keeps
 * the result in legacy_import so that it never runs again. Any difference undoes the copy and stops the start, as does
 * finding old data after new invoices were already made here: money must not silently go missing.
 * <p>
 * Runs before the web server and the jobs start.
 */
@Slf4j
@Component
@DependsOnDatabaseInitialization
@ConditionalOnProperty("app.legacy-import.source")
public class LegacyImport implements InitializingBean {
    /** In the order they are copied (a line needs its invoice). */
    private static final List<String> TABLES = List.of("fee_plans", "invoices", "invoice_lines", "payments");

    /** Each must answer the same in both databases; %s is the database. */
    private static final Map<String, String> CHECKS = new LinkedHashMap<>();

    static {
        CHECKS.put("fee plans", "select count(*), coalesce(sum(unit_price), 0) from %s.fee_plans");
        CHECKS.put("invoices", """
                select count(*), coalesce(sum(total), 0), coalesce(sum(discount), 0), coalesce(sum(previous_debt), 0),
                       coalesce(sum(amount_due), 0), coalesce(sum(paid_amount), 0), max(code) from %s.invoices""");
        CHECKS.put("invoices by status", """
                select status, count(*), sum(amount_due), sum(paid_amount) from %s.invoices
                group by status order by cast(status as char)""");
        CHECKS.put("invoice lines", """
                select count(*), coalesce(sum(amount), 0), coalesce(sum(discount), 0),
                       coalesce(sum(enrollment_id is not null), 0) from %s.invoice_lines""");
        CHECKS.put("payments", "select count(*), coalesce(sum(amount), 0), max(code) from %s.payments");
    }

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final String source;

    public LegacyImport(JdbcTemplate jdbc, TransactionTemplate transaction,
                        @Value("${app.legacy-import.source}") String source) {
        if (!source.matches("\\w*")) {
            throw new IllegalStateException("app.legacy-import.source must be a database name: " + source);
        }
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.source = source;
    }

    @Override
    public void afterPropertiesSet() {
        if (source.isEmpty() || count("legacy_import") > 0) {
            return;
        }
        Integer found = jdbc.queryForObject("""
                select count(*) from information_schema.tables
                where table_schema = ? and table_name in ('fee_plans', 'invoices', 'invoice_lines', 'payments')""",
                Integer.class, source);
        if (found == null || found < TABLES.size()) {
            log.warn("Old fee data: database {} has no fee tables (or this account can't read them); nothing copied", source);
            return;
        }
        transaction.executeWithoutResult(tx -> copy());
    }

    private void copy() {
        // First, so that a second instance starting now waits here and then fails instead of copying twice.
        jdbc.update("insert into legacy_import (id, source, imported_at) values (1, ?, now(6))", source);
        boolean oldData = TABLES.stream().anyMatch(t -> count(source + "." + t) > 0);
        boolean newData = TABLES.stream().anyMatch(t -> count(t) > 0);
        if (oldData && newData) {
            throw new IllegalStateException("Database " + source + " has fee data that was never copied, but this one "
                    + "already has its own. Copying would mix them up, so finance-service does not start. "
                    + "Empty this service's database (after a backup) or set app.legacy-import.source to nothing.");
        }
        if (newData) {
            return; // nothing old to copy; remember that it was looked at
        }
        jdbc.update("""
                insert into fee_plans (id, class_id, type, unit_price, effective_from, created_at)
                select id, class_id, type, unit_price, effective_from, created_at from %s.fee_plans""".formatted(source));
        jdbc.update("""
                insert into invoices (id, code, student_id, period, total, discount, previous_debt, amount_due, paid_amount,
                    due_date, status, issued_at, carried_to_id, reminded_at, due_soon_at, void_reason, version, created_at)
                select id, code, student_id, period, total, discount, previous_debt, amount_due, paid_amount,
                    due_date, status, issued_at, carried_to_id, reminded_at, due_soon_at, void_reason, 0, created_at
                from %s.invoices""".formatted(source));
        jdbc.update("""
                insert into invoice_lines (id, invoice_id, enrollment_id, class_id, kind, period, description, fee_type,
                    billable_sessions, planned_sessions, unit_price, discount_percent, amount, discount, reason,
                    created_by, sort_order)
                select l.id, l.invoice_id, l.enrollment_id, e.class_id, l.kind, l.period, l.description, l.fee_type,
                    l.billable_sessions, l.planned_sessions, l.unit_price, l.discount_percent, l.amount, l.discount,
                    l.reason, l.created_by, l.sort_order
                from %1$s.invoice_lines l left join %1$s.enrollments e on e.id = l.enrollment_id""".formatted(source));
        jdbc.update("""
                insert into payments (id, code, invoice_id, amount, method, paid_at, received_by, note)
                select id, code, invoice_id, amount, method, paid_at, received_by, note from %s.payments""".formatted(source));

        String here = jdbc.queryForObject("select database()", String.class);
        CHECKS.forEach((what, sql) -> {
            String before = jdbc.queryForList(sql.formatted(source)).toString();
            String after = jdbc.queryForList(sql.formatted(here)).toString();
            if (!before.equals(after)) {
                throw new IllegalStateException("Copying the old fee data went wrong (%s): %s has %s, the copy %s. Undone."
                        .formatted(what, source, before, after));
            }
            log.info("Old fee data copied and checked, {}: {}", what, after);
        });
        jdbc.update("""
                update legacy_import set fee_plans = (select count(*) from fee_plans),
                    invoices = (select count(*) from invoices), invoice_lines = (select count(*) from invoice_lines),
                    payments = (select count(*) from payments),
                    amount_due = (select coalesce(sum(amount_due), 0) from invoices),
                    amount_paid = (select coalesce(sum(amount), 0) from payments)
                where id = 1""");
    }

    private long count(String table) {
        Long rows = jdbc.queryForObject("select count(*) from " + table, Long.class);
        return rows == null ? 0 : rows;
    }
}
