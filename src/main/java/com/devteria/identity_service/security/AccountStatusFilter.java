package com.devteria.identity_service.security;

import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.UserStatus;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;
import java.util.Set;

/**
 * Runs after the JWT is accepted and checks the account itself, so that changes take effect
 * on tokens already issued:
 * <ul>
 *   <li>an account an Admin locked gets 401 ACCOUNT_LOCKED;</li>
 *   <li>an account that must change its password gets 403 PASSWORD_CHANGE_REQUIRED on every
 *       request except those it needs to change the password.</li>
 * </ul>
 */
public class AccountStatusFilter extends OncePerRequestFilter {
    /** "METHOD path", path without the context path. */
    static final Set<String> ALLOWED_BEFORE_PASSWORD_CHANGE = Set.of(
            "GET /me",
            "POST /me/change-password",
            "POST /auth/logout",
            "POST /auth/refresh");

    private final UserRepository userRepository;

    public AccountStatusFilter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken) {
            Optional<User> user = userRepository.findByUsername(authentication.getName());
            if (user.isEmpty()) {
                SecurityErrorWriter.write(response, ErrorCode.UNAUTHENTICATED);
                return;
            }
            if (user.get().getStatus() == UserStatus.LOCKED) {
                SecurityErrorWriter.write(response, ErrorCode.ACCOUNT_LOCKED);
                return;
            }
            if (user.get().isMustChangePassword() && !ALLOWED_BEFORE_PASSWORD_CHANGE.contains(key(request))) {
                SecurityErrorWriter.write(response, ErrorCode.PASSWORD_CHANGE_REQUIRED);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private static String key(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        return request.getMethod() + " " + path;
    }
}
