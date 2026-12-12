package com.devteria.identity_service.enums;

public enum NotificationType {
    ABSENCE_ALERT, MAKEUP_SCHEDULED, MAKEUP_REMOVED, INVOICE_ISSUED, PAYMENT_REMINDER,
    /** Phase 5: scores published, a published score changed, a score below the threshold, homework not done. */
    TEST_PUBLISHED, SCORE_CHANGED, LOW_SCORE, HOMEWORK_MISSED
}
