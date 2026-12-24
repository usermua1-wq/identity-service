package com.devteria.finance_service.security;

import com.devteria.finance_service.exception.AppException;
import com.devteria.finance_service.exception.ErrorCode;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.Optional;

/**
 * Who makes this request, as the identity service's GET /me answered (AccessInterceptor). authorization is their own
 * header, for calls made in their name.
 */
public record CurrentUser(String id, String username, String fullName, String role, String authorization, String ip) {
    static final String ATTRIBUTE = CurrentUser.class.getName();

    /** Empty in jobs and in calls from our own services. */
    public static Optional<CurrentUser> find() {
        RequestAttributes request = RequestContextHolder.getRequestAttributes();
        return request == null ? Optional.empty()
                : Optional.ofNullable((CurrentUser) request.getAttribute(ATTRIBUTE, RequestAttributes.SCOPE_REQUEST));
    }

    public static CurrentUser require() {
        return find().orElseThrow(() -> new AppException(ErrorCode.UNAUTHENTICATED));
    }

    public String displayName() {
        return fullName != null ? fullName : username;
    }
}
