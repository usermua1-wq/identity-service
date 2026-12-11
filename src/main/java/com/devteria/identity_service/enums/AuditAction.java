package com.devteria.identity_service.enums;

public enum AuditAction {
    CREATE,
    UPDATE,
    DELETE,
    LOCK,
    UNLOCK,
    RESET_PASSWORD,
    CHANGE_PASSWORD,
    /** The temporary lock after too many failed logins (BR-02). */
    AUTO_LOCK
}
