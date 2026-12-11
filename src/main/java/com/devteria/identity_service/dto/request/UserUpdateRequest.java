package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import lombok.*;
import lombok.experimental.FieldDefaults;

/** Contact details. Used by an Admin editing an account, and by a user editing their own profile. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UserUpdateRequest {
    String fullName;

    @Pattern(regexp = ContactPatterns.PHONE, message = "PHONE_INVALID")
    String phone;

    @Email(message = "EMAIL_INVALID")
    String email;
}
