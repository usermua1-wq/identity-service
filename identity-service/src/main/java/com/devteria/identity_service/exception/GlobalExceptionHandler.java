package com.devteria.identity_service.exception;

import com.devteria.identity_service.dto.response.ApiResponse;
import jakarta.validation.ConstraintViolation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.ErrorResponse;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Map;

@ControllerAdvice
@Slf4j
public class GlobalExceptionHandler {
    private static final String MIN_ATTRIBUTE = "min";

    @ExceptionHandler(value = Exception.class)
    ResponseEntity<ApiResponse<?>> handlingRuntimeException(Exception exception) {
        // Spring MVC errors such as 404 or 405 carry their own status.
        if (exception instanceof ErrorResponse errorResponse) {
            return ResponseEntity.status(errorResponse.getStatusCode()).body(ApiResponse.builder()
                    .code(ErrorCode.UNCATEGORIZED_EXCEPTION.getCode())
                    .message(errorResponse.getBody().getDetail())
                    .build());
        }
        log.error("Exception occurred: ", exception);
        return respond(ErrorCode.UNCATEGORIZED_EXCEPTION, ErrorCode.UNCATEGORIZED_EXCEPTION.getMessage());
    }

    @ExceptionHandler(value = MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiResponse<?>> handlingTypeMismatch(MethodArgumentTypeMismatchException exception) {
        return respond(ErrorCode.INVALID_KEY, "Parameter '" + exception.getName() + "' is not valid");
    }

    /** An outdated copy (@Version), a deadlock, or a row lock that took too long: nothing was saved, try again. */
    @ExceptionHandler(value = ConcurrencyFailureException.class)
    ResponseEntity<ApiResponse<?>> handlingConcurrency(ConcurrencyFailureException exception) {
        log.warn("Concurrent update: {}", exception.getMessage());
        return respond(ErrorCode.CONCURRENT_UPDATE, ErrorCode.CONCURRENT_UPDATE.getMessage());
    }

    @ExceptionHandler(value = AppException.class)
    ResponseEntity<ApiResponse<?>> handlingAppException(AppException exception) {
        log.info("Request failed: {} {}", exception.getErrorCode(), exception.getMessage());
        return respond(exception.getErrorCode(), exception.getMessage());
    }

    @ExceptionHandler(value = HttpMessageNotReadableException.class)
    ResponseEntity<ApiResponse<?>> handlingUnreadableBody(HttpMessageNotReadableException exception) {
        return respond(ErrorCode.INVALID_KEY, "Request body is not valid");
    }

    @ExceptionHandler(value = MethodArgumentNotValidException.class)
    ResponseEntity<ApiResponse<?>> handlingValidation(MethodArgumentNotValidException exception) {
        FieldError fieldError = exception.getFieldError();
        String enumKey = fieldError == null ? null : fieldError.getDefaultMessage();

        ErrorCode errorCode = ErrorCode.INVALID_KEY;
        Map<String, Object> attributes = null;
        try {
            errorCode = ErrorCode.valueOf(enumKey);
            attributes = fieldError.unwrap(ConstraintViolation.class).getConstraintDescriptor().getAttributes();
        } catch (IllegalArgumentException | NullPointerException e) {
            // Not an ErrorCode name: answer with INVALID_KEY.
        }
        String message = attributes == null ? errorCode.getMessage() : mapAttribute(errorCode.getMessage(), attributes);
        return respond(errorCode, message);
    }

    // Thrown by @PreAuthorize (AuthorizationDeniedException is a subclass).
    @ExceptionHandler(value = AccessDeniedException.class)
    ResponseEntity<ApiResponse<?>> handlingAccessDenied(AccessDeniedException exception) {
        return respond(ErrorCode.UNAUTHORIZED, ErrorCode.UNAUTHORIZED.getMessage());
    }

    private static ResponseEntity<ApiResponse<?>> respond(ErrorCode errorCode, String message) {
        return ResponseEntity.status(errorCode.getHttpStatusCode()).body(ApiResponse.builder()
                .code(errorCode.getCode())
                .message(message)
                .build());
    }

    private static String mapAttribute(String message, Map<String, Object> attributes) {
        Object min = attributes.get(MIN_ATTRIBUTE);
        return min == null ? message : message.replace("{" + MIN_ATTRIBUTE + "}", min.toString());
    }
}
