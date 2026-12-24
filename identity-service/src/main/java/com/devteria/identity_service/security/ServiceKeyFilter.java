package com.devteria.identity_service.security;

import com.devteria.identity_service.exception.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Lets another of our services in on /internal/**: X-Service-Key must be the shared key. The caller gets
 * ROLE_SERVICE, never a user's role. X-On-Behalf-Of (the username the service works for) is only a name for the
 * query log. Not a bean, or Spring Boot would run it on every request.
 */
public class ServiceKeyFilter extends OncePerRequestFilter {
    public static final String KEY_HEADER = "X-Service-Key";
    public static final String USER_HEADER = "X-On-Behalf-Of";

    private final byte[] key;

    public ServiceKeyFilter(String key) {
        this.key = key.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String given = request.getHeader(KEY_HEADER);
        if (given == null || !MessageDigest.isEqual(key, given.getBytes(StandardCharsets.UTF_8))) {
            SecurityErrorWriter.write(response, ErrorCode.UNAUTHENTICATED);
            return;
        }
        String user = request.getHeader(USER_HEADER);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                user == null || user.isBlank() ? "service" : user, null,
                AuthorityUtils.createAuthorityList("ROLE_SERVICE")));
        SecurityContextHolder.setContext(context);
        chain.doFilter(request, response);
    }
}
