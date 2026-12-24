package com.devteria.finance_service.security;

import com.devteria.finance_service.configuration.AppProperties;
import com.devteria.finance_service.exception.AppException;
import com.devteria.finance_service.exception.ErrorCode;
import com.devteria.finance_service.identity.IdentityClient;
import com.devteria.finance_service.identity.IdentityData;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Who may call what: /admin/** an ADMIN, /family/** a FAMILY (FamilyFeeService then checks whose child it is),
 * /internal/** our own services with the shared key, /actuator/** anyone (only the health check is exposed). Any
 * other path is refused, so a new controller is closed until it gets a rule here.
 * <p>
 * This service issues no tokens: the identity service's GET /me checks the caller's (signature, expiry, logout,
 * account locks). /me also answers an account that must still change its password, so that is checked here.
 */
@Component
@RequiredArgsConstructor
public class AccessInterceptor implements HandlerInterceptor {
    static final String KEY_HEADER = "X-Service-Key";

    private final IdentityClient identity;
    private final AppProperties properties;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // The pattern of the endpoint that will run, not the address as typed: no odd spelling can slip past.
        String path = String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
        if (path.startsWith("/actuator/")) {
            return true;
        }
        if (path.startsWith("/internal/")) {
            String given = request.getHeader(KEY_HEADER);
            if (given == null || !MessageDigest.isEqual(properties.serviceKey().getBytes(StandardCharsets.UTF_8),
                    given.getBytes(StandardCharsets.UTF_8))) {
                throw new AppException(ErrorCode.UNAUTHENTICATED);
            }
            return true;
        }
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        IdentityData.Me me = identity.me(authorization);
        String needed = path.startsWith("/admin/") ? "ADMIN" : path.startsWith("/family/") ? "FAMILY" : null;
        if (needed == null || !needed.equals(me.role())) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        if (me.mustChangePassword()) {
            throw new AppException(ErrorCode.PASSWORD_CHANGE_REQUIRED);
        }
        request.setAttribute(CurrentUser.ATTRIBUTE, new CurrentUser(me.id(), me.username(), me.fullName(), me.role(),
                authorization, request.getRemoteAddr()));
        return true;
    }
}
