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

/** One user action (one API call) with every SQL statement it ran. */
@Entity
@Table(name = "request_logs", indexes = {
        @Index(name = "ix_request_logs_occurred_at", columnList = "occurred_at"),
        @Index(name = "ix_request_logs_service_api", columnList = "service, api_name"),
        @Index(name = "ix_request_logs_request_id", columnList = "request_id"),
        @Index(name = "ix_request_logs_username", columnList = "username")
})
@Getter
@Setter
public class RequestLog {
    /**
     * Long text without @Lob: Hibernate maps it to MySQL mediumtext and H2 varchar, and unlike a CLOB it can be
     * used in lower(...) LIKE for the SQL text search.
     */
    static final int TEXT = 1_000_000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** When the request arrived. */
    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    /** The module (service) that handled it, e.g. identity-service. */
    @Column(nullable = false, length = 64)
    private String service;

    /** Convention name of the API ({@code admin.classes.list}). */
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

    /** Statements the request ran, including ones too many to keep. */
    @Column(name = "query_count", nullable = false)
    private int queryCount;

    /** Kinds of statement, as ",SELECT,UPDATE,". */
    @Column(name = "statement_types", length = 100)
    private String statementTypes;

    /** Tables named, as ",users,classes," so a table can be matched with LIKE '%,users,%'. */
    @Column(length = 2000)
    private String tables;

    /** Time spent in the database, all statements together. */
    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    /** False if any statement failed. */
    @Column(nullable = false)
    private boolean success;

    /** Message of the first statement that failed. */
    @Column(length = 1000)
    private String error;

    /** Every statement formatted with its values: what the text search looks in. */
    @Column(name = "sql_text", nullable = false, length = TEXT)
    private String sqlText;

    /** JSON array of {@code StoredQuery}: SQL with ?, parameters (masked ones "***"), time, error. */
    @Column(name = "queries_json", nullable = false, length = TEXT)
    private String queriesJson;
}
