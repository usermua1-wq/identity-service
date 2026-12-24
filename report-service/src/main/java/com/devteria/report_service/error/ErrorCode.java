package com.devteria.report_service.error;

import org.springframework.http.HttpStatus;

/**
 * Codes below 3000 and 9998/9999 mean the same as in the identity service, so the frontend reacts to them alike.
 * This service's own codes are 4001 and up.
 */
public enum ErrorCode {
    UNAUTHORIZED(1006, "You don't have permission to access", HttpStatus.FORBIDDEN),
    UNAUTHENTICATED(1007, "You need to login to access", HttpStatus.UNAUTHORIZED),
    ACCOUNT_LOCKED(1010, "This account is locked. Contact the administrator", HttpStatus.UNAUTHORIZED),
    PASSWORD_CHANGE_REQUIRED(1012, "You must change your password before continuing", HttpStatus.FORBIDDEN),
    DATE_RANGE_INVALID(1036, "The end date must not be before the start date", HttpStatus.BAD_REQUEST),
    REPORT_TYPE_INVALID(1092, "Unknown report", HttpStatus.BAD_REQUEST),
    SOURCE_UNAVAILABLE(4001, "A service this report needs is unavailable", HttpStatus.SERVICE_UNAVAILABLE),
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
