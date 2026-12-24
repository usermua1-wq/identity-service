package com.devteria.report_service.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Same envelope as the identity service: code 1000 on success. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(int code, String message, T result) {

    public static <T> ApiResponse<T> ok(T result) {
        return new ApiResponse<>(1000, null, result);
    }

    public static <T> ApiResponse<T> error(int code, String message) {
        return new ApiResponse<>(code, message, null);
    }
}
