package com.devteria.identity_service.configuration;

import com.devteria.identity_service.repository.UserRepository;
import com.devteria.identity_service.security.AccountStatusFilter;
import com.devteria.identity_service.security.JsonAccessDeniedHandler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {
    // Danh sách các API không cần xác thực (Public), chỉ áp dụng cho POST
    private static final String[] PUBLIC_ENDPOINTS = {
            "/auth/login", "/auth/verify", "/auth/logout", "/auth/refresh"
    };

    @Autowired
    CustomJwtDecoder customJwtDecoder;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity httpSecurity, UserRepository userRepository) throws Exception {
        // Không cấu hình CORS ở đây: API gateway kiểm tra Origin (CORS_ALLOWED_ORIGINS) cho mọi service.

        // Lớp 1 của kiểm soát quyền: theo vai trò. Lớp 2 (phạm vi dữ liệu) nằm ở DataScopeService.
        httpSecurity.authorizeHttpRequests(request ->
                request.requestMatchers(HttpMethod.POST, PUBLIC_ENDPOINTS).permitAll()
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers("/teacher/**").hasRole("TEACHER")
                        .requestMatchers("/family/**").hasRole("FAMILY")
                        .anyRequest().authenticated()); // Tất cả các yêu cầu còn lại phải có Token

        // Cấu hình để ứng dụng đóng vai trò là Resource Server nhận JWT
        httpSecurity.oauth2ResourceServer(oauth2 ->
                oauth2.jwt(jwtConfigurer -> jwtConfigurer.decoder(customJwtDecoder)
                        .jwtAuthenticationConverter(jwtAuthenticationConverter()))
                       .authenticationEntryPoint(new JwtAuthenticationEntryPoint())
                       .accessDeniedHandler(new JsonAccessDeniedHandler())
        );
        httpSecurity.exceptionHandling(handling -> handling.accessDeniedHandler(new JsonAccessDeniedHandler()));

        // Khóa tài khoản và bắt buộc đổi mật khẩu có hiệu lực ngay cả với token đã cấp
        httpSecurity.addFilterAfter(new AccountStatusFilter(userRepository), BearerTokenAuthenticationFilter.class);

        httpSecurity.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        // Tắt CSRF vì chúng ta dùng Token, không dùng Session (Stateless)
        httpSecurity.csrf(AbstractHttpConfigurer::disable);

        return httpSecurity.build();
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() { // Lấy quyền từ claim "scope", ví dụ ROLE_ADMIN
        JwtGrantedAuthoritiesConverter grantedAuthoritiesConverter = new JwtGrantedAuthoritiesConverter();
        grantedAuthoritiesConverter.setAuthorityPrefix("");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(grantedAuthoritiesConverter);
        return converter;
    }
}
