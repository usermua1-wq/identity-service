package com.devteria.identity_service.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

@Getter
public enum ErrorCode {
    UNCATEGORIZED_EXCEPTION(9999, "Uncategorized exception", HttpStatus.INTERNAL_SERVER_ERROR),
    INVALID_KEY(9998, "Invalid message key", HttpStatus.BAD_REQUEST),
    USER_EXISTED(1001, "User existed", HttpStatus.BAD_REQUEST),
    USERNAME_INVALID(1002, "Username must be at least {min} characters", HttpStatus.BAD_REQUEST),
    PASSWORD_INVALID(1003, "Password must be at least {min} characters", HttpStatus.BAD_REQUEST),
    USER_NOT_FOUND(1004, "User not found", HttpStatus.NOT_FOUND),
    WRONG_PASSWORD(1005, "Password or Username does not correct", HttpStatus.BAD_REQUEST),
    UNAUTHORIZED(1006, "You don't have permission to access", HttpStatus.FORBIDDEN),
    UNAUTHENTICATED(1007, "You need to login to access", HttpStatus.UNAUTHORIZED),
    TOKEN_EXPIRED(1009, "Token has expired", HttpStatus.UNAUTHORIZED),
    ACCOUNT_LOCKED(1010, "This account is locked. Contact the administrator", HttpStatus.UNAUTHORIZED),
    ACCOUNT_TEMPORARILY_LOCKED(1011, "Too many failed logins. The account is locked until {until}", HttpStatus.UNAUTHORIZED),
    PASSWORD_CHANGE_REQUIRED(1012, "You must change your password before continuing", HttpStatus.FORBIDDEN),
    WRONG_CURRENT_PASSWORD(1013, "Current password is not correct", HttpStatus.BAD_REQUEST),
    PASSWORD_UNCHANGED(1014, "The new password must differ from the current one", HttpStatus.BAD_REQUEST),
    USERNAME_FORMAT_INVALID(1015, "Username must be a phone number or an email", HttpStatus.BAD_REQUEST),
    EMAIL_INVALID(1016, "Email is not valid", HttpStatus.BAD_REQUEST),
    PHONE_INVALID(1017, "Phone number is not valid", HttpStatus.BAD_REQUEST),
    ROLE_REQUIRED(1018, "Role is required", HttpStatus.BAD_REQUEST),
    CANNOT_LOCK_SELF(1019, "You can't lock your own account", HttpStatus.BAD_REQUEST),
    FIELD_REQUIRED(1020, "A required field is missing", HttpStatus.BAD_REQUEST),
    SUBJECT_NOT_FOUND(1021, "Subject not found", HttpStatus.NOT_FOUND),
    LEVEL_NOT_FOUND(1022, "Level not found", HttpStatus.NOT_FOUND),
    ROOM_NOT_FOUND(1023, "Room not found", HttpStatus.NOT_FOUND),
    TEACHER_NOT_FOUND(1024, "Teacher not found", HttpStatus.NOT_FOUND),
    STUDENT_NOT_FOUND(1025, "Student not found", HttpStatus.NOT_FOUND),
    CLASS_NOT_FOUND(1026, "Class not found", HttpStatus.NOT_FOUND),
    ENROLLMENT_NOT_FOUND(1027, "Enrollment not found", HttpStatus.NOT_FOUND),
    NAME_EXISTED(1028, "This name is already used", HttpStatus.BAD_REQUEST),
    IN_USE(1029, "It is still in use and can't be deleted", HttpStatus.BAD_REQUEST),
    // BR-04 and BR-03 clashes: the message is in Vietnamese and names the other class, the day and the time,
    // so the frontend shows it as is.
    TEACHER_SCHEDULE_CONFLICT(1030, "The teacher already teaches another class at this time", HttpStatus.BAD_REQUEST),
    ROOM_SCHEDULE_CONFLICT(1031, "The room is already used by another class at this time", HttpStatus.BAD_REQUEST),
    CLASS_FULL(1032, "The class is full", HttpStatus.BAD_REQUEST),
    STUDENT_SCHEDULE_CONFLICT(1033, "The student already has another class at this time", HttpStatus.BAD_REQUEST),
    ALREADY_ENROLLED(1034, "The student is already in this class", HttpStatus.BAD_REQUEST),
    CLASS_CLOSED(1035, "The class is closed", HttpStatus.BAD_REQUEST),
    DATE_RANGE_INVALID(1036, "The end date must not be before the start date", HttpStatus.BAD_REQUEST),
    SCHEDULE_INVALID(1037, "The weekly schedule is not valid", HttpStatus.BAD_REQUEST),
    MAX_STUDENTS_EXCEEDS_ROOM(1038, "The class size is larger than the room's capacity", HttpStatus.BAD_REQUEST),
    MAX_STUDENTS_BELOW_ENROLLED(1039, "The class size is smaller than the number of students in it", HttpStatus.BAD_REQUEST),
    TEACHER_INACTIVE(1040, "The teacher no longer works at the center", HttpStatus.BAD_REQUEST),
    TEACHER_SUBJECT_MISMATCH(1041, "The teacher doesn't teach this subject", HttpStatus.BAD_REQUEST),
    STUDENT_INACTIVE(1042, "The student is inactive", HttpStatus.BAD_REQUEST),
    ENROLLMENT_STATUS_INVALID(1043, "This change isn't allowed in the enrollment's current status", HttpStatus.BAD_REQUEST),
    REPLACEMENT_REQUIRED(1044, "Choose a replacement teacher for every class that isn't closed", HttpStatus.BAD_REQUEST),
    STUDENT_HAS_ENROLLMENTS(1045, "The student is still in a class", HttpStatus.BAD_REQUEST),
    NOT_FAMILY_ACCOUNT(1046, "Only a FAMILY account can be linked to a student", HttpStatus.BAD_REQUEST),
    ALREADY_LINKED(1047, "The account is already linked to this student", HttpStatus.BAD_REQUEST),
    ROOM_CAPACITY_TOO_SMALL(1048, "An open class in this room has more seats than the new capacity", HttpStatus.BAD_REQUEST),
    CONTACT_REQUIRED(1049, "A phone number or an email is required", HttpStatus.BAD_REQUEST),
    VALUE_OUT_OF_RANGE(1050, "A value is out of range", HttpStatus.BAD_REQUEST),
    SESSION_NOT_FOUND(1051, "Session not found", HttpStatus.NOT_FOUND),
    SESSION_STATUS_INVALID(1052, "This change isn't allowed in the session's current status", HttpStatus.BAD_REQUEST),
    SESSION_NOT_STARTED(1053, "The session hasn't started yet", HttpStatus.BAD_REQUEST),
    // BR-05: after the edit window only the Admin may change attendance.
    ATTENDANCE_LOCKED(1054, "Attendance can no longer be changed by the teacher. Ask the Admin", HttpStatus.FORBIDDEN),
    STUDENT_NOT_IN_SESSION(1055, "The student isn't in this session", HttpStatus.BAD_REQUEST),
    // BR-06
    ABSENCE_TOO_LATE(1056, "Absences must be reported before the session starts", HttpStatus.BAD_REQUEST),
    ABSENCE_EXISTED(1057, "This absence is already reported", HttpStatus.BAD_REQUEST),
    ABSENCE_NOT_FOUND(1058, "Absence notice not found", HttpStatus.NOT_FOUND),
    // BR-07. The message says which limit was hit.
    MAKEUP_LIMIT(1059, "The student has used all makeups for this class this month", HttpStatus.BAD_REQUEST),
    SESSION_FULL(1060, "The room has no free seat in this session", HttpStatus.BAD_REQUEST),
    MAKEUP_NOT_ALLOWED(1061, "This session can't be used as a makeup", HttpStatus.BAD_REQUEST),
    NOTIFICATION_NOT_FOUND(1062, "Notification not found", HttpStatus.NOT_FOUND),
    TIME_INVALID(1063, "The end time must be after the start time", HttpStatus.BAD_REQUEST),
    TIME_IN_PAST(1064, "The new time must be later than now", HttpStatus.BAD_REQUEST),
    FEE_PLAN_NOT_FOUND(1065, "Fee plan not found", HttpStatus.NOT_FOUND),
    FEE_PLAN_EXISTED(1066, "The class already has a fee plan from that date", HttpStatus.BAD_REQUEST),
    FEE_PLAN_IN_USE(1067, "A fee plan already in effect can't be deleted; add a new one instead", HttpStatus.BAD_REQUEST),
    INVOICE_NOT_FOUND(1068, "Invoice not found", HttpStatus.NOT_FOUND),
    INVOICE_STATUS_INVALID(1069, "This isn't allowed in the invoice's current status", HttpStatus.BAD_REQUEST),
    INVOICE_HAS_PAYMENTS(1070, "An invoice with payments can't be voided; add an adjustment line instead", HttpStatus.BAD_REQUEST),
    INVOICE_LOCKED(1071, "What was left on this invoice moved to a newer one; use the newest invoice", HttpStatus.BAD_REQUEST),
    PAYMENT_TOO_LARGE(1072, "The payment is more than what is left to pay", HttpStatus.BAD_REQUEST),
    PAYMENT_NOT_FOUND(1073, "Payment not found", HttpStatus.NOT_FOUND),
    PERIOD_INVALID(1074, "The month must be written as yyyy-MM", HttpStatus.BAD_REQUEST),
    AMOUNT_INVALID(1075, "The amount must not be zero", HttpStatus.BAD_REQUEST),
    HOMEWORK_NOT_FOUND(1076, "Homework not found", HttpStatus.NOT_FOUND),
    TEST_NOT_FOUND(1077, "Test not found", HttpStatus.NOT_FOUND),
    SCORE_INVALID(1078, "A score must be between 0 and the max score, with at most one decimal", HttpStatus.BAD_REQUEST),
    MAX_SCORE_INVALID(1079, "The max score must be above 0 and at most 1000, with at most one decimal", HttpStatus.BAD_REQUEST),
    STUDENT_NOT_IN_CLASS(1080, "The student isn't in this class", HttpStatus.BAD_REQUEST),
    TEST_PUBLISHED(1081, "A published test can't be deleted", HttpStatus.BAD_REQUEST),
    HOMEWORK_HAS_RESULTS(1082, "Homework that has been marked can't be deleted", HttpStatus.BAD_REQUEST),
    COMMENT_NOT_FOUND(1083, "Comment not found", HttpStatus.NOT_FOUND),
    MAX_SCORE_TOO_LOW(1084, "The max score is lower than a score already entered", HttpStatus.BAD_REQUEST),
    LINK_INVALID(1085, "The link must start with http:// or https://", HttpStatus.BAD_REQUEST),
    SETTING_INVALID(1086, "A setting is out of its allowed range", HttpStatus.BAD_REQUEST),
    ANNOUNCEMENT_NOT_FOUND(1087, "Announcement not found", HttpStatus.NOT_FOUND),
    ANNOUNCEMENT_SCOPE_INVALID(1088, "This audience isn't allowed or is incomplete", HttpStatus.BAD_REQUEST),
    ANNOUNCEMENT_STATUS_INVALID(1089, "Only a scheduled announcement can be cancelled", HttpStatus.BAD_REQUEST),
    MESSAGE_NOT_ALLOWED(1090, "You can't message this account", HttpStatus.FORBIDDEN),
    CONVERSATION_NOT_FOUND(1091, "Conversation not found", HttpStatus.NOT_FOUND),
    REPORT_TYPE_INVALID(1092, "Unknown report", HttpStatus.BAD_REQUEST),
    BACKUP_FAILED(1093, "The backup could not be made", HttpStatus.INTERNAL_SERVER_ERROR),
    BACKUP_NOT_FOUND(1094, "Backup file not found", HttpStatus.NOT_FOUND),
    ;
    private final int code;
    private final String message;
    private final HttpStatusCode httpStatusCode;

    ErrorCode(int code, String message, HttpStatusCode httpStatusCode) {
        this.code = code;
        this.message = message;
        this.httpStatusCode = httpStatusCode;
    }
}
