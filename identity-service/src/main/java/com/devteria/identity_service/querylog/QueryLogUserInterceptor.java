package com.devteria.identity_service.querylog;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Notes who is logged in while the security context still exists (it is cleared before {@link QueryLogFilter}
 * finishes).
 */
public class QueryLogUserInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        QueryLogContext context = QueryLogContext.current();
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (context != null && auth != null && auth.isAuthenticated()
                && !(auth instanceof AnonymousAuthenticationToken)) {
            context.username = auth.getName();
        }
        return true;
    }
}
