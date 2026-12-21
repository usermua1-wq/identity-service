package com.devteria.identity_service.service;

import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * BR-01 as decided for phase 1: ADMIN may use any username; TEACHER and FAMILY use a phone number or an email.
 * Usernames are normalized the same way on create and on login, so "0912 345 678" and "0912345678" are one user.
 */
public final class Usernames {
    private static final Pattern PHONE = Pattern.compile("^(0|\\+84)\\d{9,10}$");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PHONE_SEPARATORS = Pattern.compile("[\\s.\\-]");

    private Usernames() {
    }

    /** Trims; lowercases an email; removes spaces, dots and dashes from a phone number. */
    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.contains("@")) {
            return value.toLowerCase(Locale.ROOT);
        }
        String digits = PHONE_SEPARATORS.matcher(value).replaceAll("");
        return isPhone(digits) ? digits : value;
    }

    public static void validate(String normalized, Role role) {
        if (role != Role.ADMIN && !isPhone(normalized) && !isEmail(normalized)) {
            throw new AppException(ErrorCode.USERNAME_FORMAT_INVALID);
        }
    }

    public static boolean isPhone(String value) {
        return value != null && PHONE.matcher(value).matches();
    }

    public static boolean isEmail(String value) {
        return value != null && EMAIL.matcher(value).matches();
    }
}
