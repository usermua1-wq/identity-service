package com.devteria.identity_service.security;

import com.devteria.identity_service.dto.response.ApiResponse;
import com.devteria.identity_service.exception.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;

import java.io.IOException;

/** Writes an ApiResponse error from inside the security filter chain, where @ControllerAdvice doesn't apply. */
public final class SecurityErrorWriter {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private SecurityErrorWriter() {
    }

    public static void write(HttpServletResponse response, ErrorCode errorCode) throws IOException {
        response.setStatus(errorCode.getHttpStatusCode().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        ApiResponse<?> body = ApiResponse.builder()
                .code(errorCode.getCode())
                .message(errorCode.getMessage())
                .build();
        response.getWriter().write(OBJECT_MAPPER.writeValueAsString(body));
        response.flushBuffer();
    }
}
