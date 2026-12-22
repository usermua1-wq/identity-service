package com.devteria.log_service.security;

import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.servlet.HandlerInterceptor;

import com.devteria.log_service.config.AppLogProperties;
import com.devteria.log_service.error.AppException;
import com.devteria.log_service.error.ErrorCode;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Only an ADMIN may read query logs (they hold every value the system stored). The log service issues no tokens,
 * so it asks the identity service: it forwards the caller's {@code Authorization} header to {@code GET /me}.
 * That call also applies the identity service's own checks (signature, expiry, logout, account lock, forced
 * password change). No token or a rejected one → 401 (1007); another role → 403 (1006); identity service
 * unreachable → 503 (3002).
 */
@Component
public class AdminOnlyInterceptor implements HandlerInterceptor {
    /** Tells the identity service not to log the queries of this check: reading the log must not fill the log. */
    static final String NO_QUERY_LOG = "X-Query-Log";

    private final RestClient restClient;
    private final AppLogProperties properties;

    public AdminOnlyInterceptor(RestClient identityRestClient, AppLogProperties properties) {
        this.restClient = identityRestClient;
        this.properties = properties;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        Map<?, ?> body;
        try {
            body = restClient.get()
                    .uri(properties.identityMeUri())
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .header(NO_QUERY_LOG, "off")
                    .retrieve()
                    .body(Map.class);
        } catch (RestClientResponseException e) {
            HttpStatusCode status = e.getStatusCode();
            if (status.value() == 401) {
                throw new AppException(ErrorCode.UNAUTHENTICATED);
            }
            if (status.value() == 403) {
                throw new AppException(ErrorCode.UNAUTHORIZED);
            }
            throw new AppException(ErrorCode.IDENTITY_UNAVAILABLE);
        } catch (ResourceAccessException e) {
            throw new AppException(ErrorCode.IDENTITY_UNAVAILABLE);
        }
        Object result = body == null ? null : body.get("result");
        Object role = result instanceof Map<?, ?> me ? me.get("role") : null;
        if (!"ADMIN".equals(role)) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        if (result instanceof Map<?, ?> me && me.get("username") != null) {
            request.setAttribute("log.reader", me.get("username"));
        }
        return true;
    }
}
