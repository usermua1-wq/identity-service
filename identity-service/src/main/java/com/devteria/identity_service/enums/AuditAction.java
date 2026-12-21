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
    AUTO_LOCK,
    /** A class is closed (AD-05). */
    CLOSE,
    /** A teacher stops or resumes working at the center (AD-04). */
    DEACTIVATE,
    ACTIVATE,
    /** A FAMILY account is linked to or unlinked from a student (AD-02). */
    LINK,
    UNLINK,
    /** A session is cancelled, or an absence notice is withdrawn (phase 3). */
    CANCEL,
    /** An invoice is issued to the family, or voided (phase 4). */
    ISSUE,
    VOID,
    /** Payment reminders sent to families (phase 4). */
    REMIND,
    /** Test scores are shown to families (phase 5). */
    PUBLISH
}
