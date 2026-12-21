package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.UserStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UserDTO {
    String id;
    String username;
    Role role;
    UserStatus status;
    boolean mustChangePassword;
    Instant lockedUntil;
    Instant lastLogin;
    Instant createdAt;
    String fullName;
    String phone;
    String email;
}
