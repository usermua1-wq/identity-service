package com.devteria.identity_service.enums;

/**
 * LOCKED is a lock set by an Admin and lasts until an Admin unlocks the account.
 * The temporary lock after too many failed logins is User.lockedUntil instead, and expires on its own.
 */
public enum UserStatus {
    ACTIVE,
    LOCKED
}
