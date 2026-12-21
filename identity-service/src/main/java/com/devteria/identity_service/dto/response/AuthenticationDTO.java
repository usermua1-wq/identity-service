package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.enums.Role;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AuthenticationDTO {
    String token;
    boolean authenticated;
    /** The frontend sends the user to /admin, /teacher or /family by this. */
    Role role;
    boolean mustChangePassword;
}
