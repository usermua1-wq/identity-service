package com.devteria.finance_service.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

/**
 * Codes below 2000 and 9998/9999 mean the same as in the identity service, where the fee codes 1065–1075 come from,
 * so the frontend shows them alike. This service's own codes are 5001 and up.
 */
@Getter
public enum ErrorCode {
    UNAUTHORIZED(1006, "You don't have permission to access", HttpStatus.FORBIDDEN),
    UNAUTHENTICATED(1007, "You need to login to access", HttpStatus.UNAUTHORIZED),
    ACCOUNT_LOCKED(1010, "This account is locked. Contact the administrator", HttpStatus.UNAUTHORIZED),
    PASSWORD_CHANGE_REQUIRED(1012, "You must change your password before continuing", HttpStatus.FORBIDDEN),
    FIELD_REQUIRED(1020, "A required field is missing", HttpStatus.BAD_REQUEST),
    CLASS_NOT_FOUND(1026, "Class not found", HttpStatus.NOT_FOUND),
    VALUE_OUT_OF_RANGE(1050, "A value is out of range", HttpStatus.BAD_REQUEST),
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
    CONCURRENT_UPDATE(1104, "Someone else changed this at the same time; reload and try again", HttpStatus.CONFLICT),

    IDENTITY_UNAVAILABLE(5001, "The identity service is unavailable; nothing was changed", HttpStatus.SERVICE_UNAVAILABLE),

    INVALID_KEY(9998, "Invalid message key", HttpStatus.BAD_REQUEST),
    UNCATEGORIZED_EXCEPTION(9999, "Uncategorized exception", HttpStatus.INTERNAL_SERVER_ERROR);

    private final int code;
    private final String message;
    private final HttpStatusCode httpStatusCode;

    ErrorCode(int code, String message, HttpStatusCode httpStatusCode) {
        this.code = code;
        this.message = message;
        this.httpStatusCode = httpStatusCode;
    }
}
