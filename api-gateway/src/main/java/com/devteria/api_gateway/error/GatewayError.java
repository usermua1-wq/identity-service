package com.devteria.api_gateway.error;

import org.springframework.http.HttpStatus;

/**
 * Errors the gateway answers itself, in the same {@code ApiResponse} shape as the services ({@code code},
 * {@code message}). 1007 matches the identity service's UNAUTHENTICATED so the frontend treats it the same way;
 * the gateway's own codes are 2001 and up, apart from the services' 1xxx codes.
 */
public enum GatewayError {
    UNAUTHENTICATED(1007, "You need to login to access", HttpStatus.UNAUTHORIZED),
    TOO_MANY_REQUESTS(2001, "Too many requests, try again later", HttpStatus.TOO_MANY_REQUESTS),
    SERVICE_UNAVAILABLE(2002, "Service is unavailable", HttpStatus.SERVICE_UNAVAILABLE),
    GATEWAY_TIMEOUT(2003, "Service took too long to answer", HttpStatus.GATEWAY_TIMEOUT),
    NOT_FOUND(2004, "No such API", HttpStatus.NOT_FOUND),
    OVERLOADED(2005, "Server is overloaded, try again later", HttpStatus.SERVICE_UNAVAILABLE),
    BODY_TOO_LARGE(2006, "Request body is too large", HttpStatus.PAYLOAD_TOO_LARGE),
    UNCATEGORIZED(9999, "Uncategorized exception", HttpStatus.INTERNAL_SERVER_ERROR);

    private final int code;
    private final String message;
    private final HttpStatus status;

    GatewayError(int code, String message, HttpStatus status) {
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
