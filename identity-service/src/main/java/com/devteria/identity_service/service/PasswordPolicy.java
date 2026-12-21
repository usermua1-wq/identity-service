package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppSecurityProperties;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

@Component
@RequiredArgsConstructor
public class PasswordPolicy {
    // No 0/O, 1/l/I, so a temporary password can be read out or copied by hand.
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    private static final int TEMPORARY_LENGTH = 10;

    private final AppSecurityProperties properties;
    private final SecureRandom random = new SecureRandom();

    public void check(String password) {
        if (password == null || password.length() < properties.minPasswordLength()) {
            throw new AppException(ErrorCode.PASSWORD_INVALID, ErrorCode.PASSWORD_INVALID.getMessage()
                    .replace("{min}", String.valueOf(properties.minPasswordLength())));
        }
    }

    public String generateTemporary() {
        int length = Math.max(TEMPORARY_LENGTH, properties.minPasswordLength());
        StringBuilder password = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            password.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return password.toString();
    }
}
