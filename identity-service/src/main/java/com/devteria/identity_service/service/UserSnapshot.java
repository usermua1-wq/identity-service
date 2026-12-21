package com.devteria.identity_service.service;

import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.UserStatus;

import java.time.Instant;

/** What the audit log records about a user. Leaves out the password hash and login counters on purpose. */
public record UserSnapshot(
        String id,
        String username,
        Role role,
        UserStatus status,
        boolean mustChangePassword,
        Instant lockedUntil,
        String fullName,
        String phone,
        String email) {

    public static UserSnapshot of(User user) {
        return new UserSnapshot(user.getId(), user.getUsername(), user.getRole(), user.getStatus(),
                user.isMustChangePassword(), user.getLockedUntil(), user.getFullName(), user.getPhone(),
                user.getEmail());
    }
}
