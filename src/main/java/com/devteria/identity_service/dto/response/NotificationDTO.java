package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Notification;
import com.devteria.identity_service.enums.NotificationType;

import java.time.Instant;

public record NotificationDTO(Long id, NotificationType type, String title, String message, String studentId,
                              String sessionId, String invoiceId, String announcementId, Instant createdAt,
                              Instant readAt) {
    public static NotificationDTO of(Notification n) {
        return new NotificationDTO(n.getId(), n.getType(), n.getTitle(), n.getMessage(), n.getStudentId(),
                n.getSessionId(), n.getInvoiceId(), n.getAnnouncementId(), n.getCreatedAt(), n.getReadAt());
    }
}
