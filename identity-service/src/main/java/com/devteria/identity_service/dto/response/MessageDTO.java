package com.devteria.identity_service.dto.response;

import java.time.Instant;

public record MessageDTO(Long id, String senderId, boolean mine, String content, Instant createdAt, Instant readAt) {
}
