package com.devteria.identity_service.security;

import com.devteria.identity_service.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;

/** The 403 for URL rules in SecurityConfig, such as a TEACHER calling /admin/**. */
public class JsonAccessDeniedHandler implements AccessDeniedHandler {
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException exception)
            throws IOException {
        SecurityErrorWriter.write(response, ErrorCode.UNAUTHORIZED);
    }
}
