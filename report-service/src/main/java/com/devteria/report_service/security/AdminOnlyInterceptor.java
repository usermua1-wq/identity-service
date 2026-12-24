package com.devteria.report_service.security;

import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.servlet.HandlerInterceptor;

import com.devteria.report_service.config.AppProperties;
import com.devteria.report_service.error.AppException;
import com.devteria.report_service.error.ErrorCode;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Lets only an ADMIN through. This service issues no tokens, so it forwards the caller's Authorization to the
 * identity service's GET /me, which also applies signature, expiry, logout and account locks. /me answers an
 * account that must still change its password, so that is checked here.
 */
@Component
public class AdminOnlyInterceptor implements HandlerInterceptor {
    /** Request attribute: the Admin's username. */
    public static final String USERNAME = "report.username";

    private final RestClient restClient;
    private final AppProperties properties;

    public AdminOnlyInterceptor(RestClient restClient, AppProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        Object result = me(authorization).get("result");
        if (!(result instanceof Map<?, ?> me) || !"ADMIN".equals(me.get("role"))) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        if (Boolean.TRUE.equals(me.get("mustChangePassword"))) {
            throw new AppException(ErrorCode.PASSWORD_CHANGE_REQUIRED);
        }
        request.setAttribute(USERNAME, me.get("username"));
        return true;
    }

    private Map<?, ?> me(String authorization) {
        try {
            Map<?, ?> body = restClient.get().uri(properties.identityUri() + "/me")
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .retrieve().body(Map.class);
            return body == null ? Map.of() : body;
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 401) {
                throw new AppException(e.getResponseBodyAsString().contains("\"code\":" + ErrorCode.ACCOUNT_LOCKED.code())
                        ? ErrorCode.ACCOUNT_LOCKED : ErrorCode.UNAUTHENTICATED);
            }
            if (e.getStatusCode().value() == 403) {
                throw new AppException(ErrorCode.UNAUTHORIZED);
            }
            throw new AppException(ErrorCode.SOURCE_UNAVAILABLE);
        } catch (RestClientException e) {
            throw new AppException(ErrorCode.SOURCE_UNAVAILABLE);
        }
    }
}
