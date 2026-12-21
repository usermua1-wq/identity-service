package com.devteria.identity_service.dto.request;

import com.devteria.identity_service.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

/** Admin creates an account. The server generates the temporary password. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UserCreationRequest {
    @NotBlank(message = "FIELD_REQUIRED")
    @Size(min = 3, message = "USERNAME_INVALID")
    String username;

    @NotNull(message = "ROLE_REQUIRED")
    Role role;

    String fullName;

    @Pattern(regexp = ContactPatterns.PHONE, message = "PHONE_INVALID")
    String phone;

    @Email(message = "EMAIL_INVALID")
    String email;
}
