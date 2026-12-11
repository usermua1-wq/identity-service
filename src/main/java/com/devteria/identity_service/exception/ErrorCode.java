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
