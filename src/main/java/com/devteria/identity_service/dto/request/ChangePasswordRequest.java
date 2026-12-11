package com.devteria.identity_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ChangePasswordRequest {
    @NotBlank(message = "FIELD_REQUIRED")
    String currentPassword;

    // The minimum length is configurable, so it is checked in the service.
    @NotBlank(message = "FIELD_REQUIRED")
    String newPassword;
}
