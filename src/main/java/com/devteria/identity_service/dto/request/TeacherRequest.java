package com.devteria.identity_service.dto.request;

import com.devteria.identity_service.enums.TeacherType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.List;

/**
 * Create or edit a teacher (AD-04). On create, the account's username is the phone number,
 * or the email when there is no phone.
 */
public record TeacherRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        String fullName,
        @Pattern(regexp = ContactPatterns.PHONE, message = "PHONE_INVALID")
        String phone,
        @Email(message = "EMAIL_INVALID")
        String email,
        @NotNull(message = "FIELD_REQUIRED")
        TeacherType type,
        List<String> subjectIds) {
}
