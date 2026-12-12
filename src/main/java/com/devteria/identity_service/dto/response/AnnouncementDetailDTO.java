package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.enums.Role;

import java.time.Instant;
import java.util.List;

/** AD-11: an announcement with who got it and who read or confirmed it. */
public record AnnouncementDetailDTO(AnnouncementDTO announcement, List<Recipient> recipients) {
    public record Recipient(String userId, String username, String fullName, Role role, Instant readAt, Instant ackAt) {
    }
}
