package com.devteria.identity_service.configuration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Stops the app at startup when the token signing key is unusable: too short for HS512, or the one that was in Git
 * until 2026-12-23 (anybody who can read the repository could sign an ADMIN token with it).
 */
@Component
public class JwtKeyCheck {
    static final int MIN_BYTES = 64;
    private static final String LEAKED_KEY_SHA256 = "3fd63fc61480b7ef579959e4c4cdf18cff7e372e2fb85e1532d4b5a83158013f";

    public JwtKeyCheck(@Value("${spring.jwt.signingKey}") String key) {
        byte[] bytes = key.trim().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_BYTES) {
            throw new IllegalStateException("JWT_SIGNING_KEY must have at least " + MIN_BYTES
                    + " characters. Make one with: openssl rand -hex 64");
        }
        if (LEAKED_KEY_SHA256.equals(sha256(bytes))) {
            throw new IllegalStateException("JWT_SIGNING_KEY is the old key that was committed to Git. "
                    + "Make a new one with: openssl rand -hex 64");
        }
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
