package com.devteria.identity_service.configuration;

import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.UserStatus;
import com.devteria.identity_service.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@Slf4j
public class ApplicationInitConfig {
    @Autowired
    PasswordEncoder passwordEncoder;

    @Value("${app.init.admin-username:admin}")
    String adminUsername;

    @Value("${app.init.admin-password:admin}")
    String adminPassword;

    /** Creates the first ADMIN account when there is none. It must change its password at first login. */
    @Bean
    ApplicationRunner applicationRunner(UserRepository userRepository) {
        return args -> {
            if (!userRepository.existsByRole(Role.ADMIN) && !userRepository.existsByUsername(adminUsername)) {
                userRepository.save(User.builder()
                        .username(adminUsername)
                        .passwordHash(passwordEncoder.encode(adminPassword))
                        .role(Role.ADMIN)
                        .status(UserStatus.ACTIVE)
                        .mustChangePassword(true)
                        .build());
                log.warn("Admin account '{}' has been created with the default password. It must be changed at first login.",
                        adminUsername);
            }
        };
    }
}
