package com.devteria.identity_service.dto.response;

import java.time.Instant;

public record BackupDTO(String name, long size, Instant createdAt) {
}
