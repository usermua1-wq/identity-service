package com.devteria.identity_service.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;

@Configuration
public class AppConfig {
    /** Time source for account rules such as the temporary lock, so tests can move time forward. */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }

    // Here rather than in SecurityConfig: AuthenticationService needs it, and SecurityConfig needs
    // AuthenticationService (through CustomJwtDecoder), which would be a cycle.
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }
}
