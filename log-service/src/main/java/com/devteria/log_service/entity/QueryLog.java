package com.devteria.log_service.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;

import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** One SQL statement one of the services ran, with where it came from. */
@Entity
@Table(name = "query_logs", indexes = {
        @Index(name = "ix_query_logs_occurred_at", columnList = "occurred_at"),
        @Index(name = "ix_query_logs_service_api", columnList = "service, api_name"),
        @Index(name = "ix_query_logs_request_id", columnList = "request_id"),
        @Index(name = "ix_query_logs_username", columnList = "username"),
        @Index(name = "ix_query_logs_statement_type", columnList = "statement_type")
})
@Getter
@Setter
public class QueryLog {
    /**
     * Long text without @Lob: Hibernate maps it to MySQL mediumtext and H2 varchar, and unlike a CLOB it can be
     * used in lower(...) LIKE for the SQL text search.
     */
    static final int TEXT = 1_000_000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    /** The module (service) that ran the query, e.g. identity-service. */
    @Column(nullable = false, length = 64)
    private String service;

    /** REQUEST, JOB, STARTUP or BACKGROUND. */
    @Column(nullable = false, length = 16)
    private String source;

    /** Convention name of the API ({@code admin.classes.list}) or job ({@code job.sessionJobs.generate}). */
    @Column(name = "api_name", length = 200)
    private String apiName;

    @Column(name = "http_method", length = 10)
    private String httpMethod;

    @Column(length = 500)
    private String path;

    @Column(name = "path_pattern", length = 300)
    private String pathPattern;

    @Column(name = "http_status")
    private Integer httpStatus;

    @Column(name = "request_id", length = 64)
    private String requestId;

    @Column(length = 100)
    private String username;

    @Column(length = 100)
    private String thread;

    /** SELECT, INSERT, UPDATE, DELETE or OTHER. */
    @Column(name = "statement_type", nullable = false, length = 10)
    private String statementType;

    /** Tables the statement names, as ",users,classes," so a table can be matched with LIKE '%,users,%'. */
    @Column(length = 500)
    private String tables;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    @Column(nullable = false)
    private boolean success;

    @Column(length = 1000)
    private String error;

    @Column(name = "param_count", nullable = false)
    private int paramCount;

    /** The SQL as the driver got it, with ? placeholders. */
    @Column(name = "raw_sql", nullable = false, length = TEXT)
    private String rawSql;

    /** Formatted SQL with the values filled in and {@code --[name]} beside them. */
    @Column(name = "pretty_sql", nullable = false, length = TEXT)
    private String prettySql;

    /** JSON array of {index, name, type, value}; masked values are "***". */
    @Column(name = "params_json", length = TEXT)
    private String paramsJson;
}
