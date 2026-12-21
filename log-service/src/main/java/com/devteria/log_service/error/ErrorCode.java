package com.devteria.log_service.error;

import org.springframework.http.HttpStatus;

/**
 * Answers of the log service. 1006/1007 mean the same as in the identity service (the frontend reacts to them);
 * the log service's own codes are 3001 and up.
 */
public enum ErrorCode {
    UNAUTHORIZED(1006, "You do not have permission", HttpStatus.FORBIDDEN),
    UNAUTHENTICATED(1007, "You need to login to access", HttpStatus.UNAUTHORIZED),
    INVALID_INGEST_KEY(3001, "Invalid ingest key", HttpStatus.UNAUTHORIZED),
    IDENTITY_UNAVAILABLE(3002, "Identity service is unavailable", HttpStatus.SERVICE_UNAVAILABLE),
    QUERY_LOG_NOT_FOUND(3003, "Query log not found", HttpStatus.NOT_FOUND),
    BATCH_TOO_LARGE(3004, "Too many queries in one batch", HttpStatus.BAD_REQUEST),
    INVALID_KEY(9998, "Invalid message key", HttpStatus.BAD_REQUEST),
    UNCATEGORIZED(9999, "Uncategorized exception", HttpStatus.INTERNAL_SERVER_ERROR);

    private final int code;
    private final String message;
    private final HttpStatus status;

    ErrorCode(int code, String message, HttpStatus status) {
        this.code = code;
        this.message = message;
        this.status = status;
    }

    public int code() {
        return code;
    }

    public String message() {
        return message;
    }

    public HttpStatus status() {
        return status;
    }
}
