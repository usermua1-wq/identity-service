package com.devteria.identity_service.enums;

/**
 * AD-13: parameters the Admin changes on the Settings screen (stored in app_settings, read on every use, so a change
 * takes effect at once). Without a stored value, the default comes from application.yaml. All values are integers
 * within [min, max].
 */
public enum SettingKey {
    /** BR-06: an absence must be reported at least this many minutes before the session starts (app.sessions). */
    ABSENCE_NOTICE_LEAD_MINUTES(0, 7 * 24 * 60),
    /** BR-07: makeups per student, class and month (app.sessions). */
    MAX_MAKEUPS_PER_MONTH(0, 31),
    /** BR-05: hours after a session ends during which its teacher may still change attendance (app.sessions). */
    ATTENDANCE_EDIT_HOURS(0, 24 * 30),
    /** AD-10: the day of the month the DRAFT invoices are made (app.fees). */
    INVOICE_DAY(1, 28),
    /** AD-10: days from issuing an invoice to its due date (app.fees). */
    INVOICE_DUE_DAYS(1, 90),
    /** PH-11: families are reminded this many days before an invoice is due; 0 turns it off (app.fees). */
    FEE_REMINDER_DAYS(0, 30),
    /** PH-11: a published score below this percentage of the max alerts the family (app.learning). */
    LOW_SCORE_PERCENT(0, 100),
    /** GV-11: absences in a month from which a student is listed as absent often (app.learning). */
    FREQUENT_ABSENCES(1, 31);

    private final int min;
    private final int max;

    SettingKey(int min, int max) {
        this.min = min;
        this.max = max;
    }

    public int min() {
        return min;
    }

    public int max() {
        return max;
    }
}
