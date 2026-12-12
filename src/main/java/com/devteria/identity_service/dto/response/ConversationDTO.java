package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.enums.Role;

import java.time.Instant;

/**
 * A conversation as one member sees it. otherDetail explains who the other member is (the children, or the classes).
 * canSend is false once BR-15 no longer allows it (the teacher stopped teaching the child); history stays readable.
 */
public record ConversationDTO(String id, String otherUserId, String otherName, Role otherRole, String otherDetail,
                              String lastMessage, Instant lastMessageAt, long unread, boolean canSend) {
}
