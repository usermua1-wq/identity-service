package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.enums.AnnouncementAudience;
import com.devteria.identity_service.enums.AnnouncementScope;
import com.devteria.identity_service.enums.AnnouncementStatus;

import java.time.Instant;

/** AD-11: an announcement as its sender sees it, with the read rate (recipients fixed when sent). */
public record AnnouncementDTO(String id, String title, String content, String attachment, AnnouncementScope scope,
                              String scopeRef, String scopeName, AnnouncementAudience audience, boolean requireAck,
                              Instant scheduledAt, Instant sentAt, AnnouncementStatus status, String senderName,
                              Instant createdAt, long recipients, long read, long acknowledged) {
}
