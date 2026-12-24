package com.devteria.finance_service.querylog;

import org.springframework.web.servlet.HandlerInterceptor;

import com.devteria.finance_service.security.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Starts the recording: the controller runs next, so queries from here on belong to the user's action. Runs after
 * AccessInterceptor, which knows the user.
 */
public class QueryLogUserInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        QueryLogContext context = QueryLogContext.current();
        if (context == null) {
            return true;
        }
        context.recording = true;
        CurrentUser.find().ifPresent(user -> context.username = user.username());
        return true;
    }
}
