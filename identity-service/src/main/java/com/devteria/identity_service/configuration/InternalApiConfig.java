package com.devteria.identity_service.configuration;

import com.devteria.identity_service.security.ServiceKeyFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

/**
 * /internal/**: what the other services (report-service) read from here. A shared key instead of a user's token;
 * a user token opens nothing here. The gateway answers 404 for these paths (app.gateway.blocked-paths).
 */
@Configuration
public class InternalApiConfig {

    @Bean
    @Order(1) // before SecurityConfig's chain, which takes every other path
    SecurityFilterChain internalFilterChain(HttpSecurity http, AppInternalProperties properties) throws Exception {
        return http.securityMatcher("/internal/**")
                .authorizeHttpRequests(r -> r.anyRequest().hasRole("SERVICE"))
                .addFilterBefore(new ServiceKeyFilter(properties.key()), AuthorizationFilter.class)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable)
                .build();
    }
}
