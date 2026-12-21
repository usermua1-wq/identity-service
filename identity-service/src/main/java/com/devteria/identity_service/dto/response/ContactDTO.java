package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.enums.Role;

/** Someone the current user may message (BR-15), with what links them. */
public record ContactDTO(String userId, String name, Role role, String detail) {
}
