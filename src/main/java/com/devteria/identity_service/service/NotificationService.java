package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.response.NotificationDTO;
import com.devteria.identity_service.dto.response.PageDTO;
import com.devteria.identity_service.entity.AccountStudent;
import com.devteria.identity_service.entity.Notification;
import com.devteria.identity_service.enums.NotificationType;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.AccountStudentRepository;
import com.devteria.identity_service.repository.NotificationRepository;
import com.devteria.identity_service.security.CurrentUserProvider;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/** In-web alerts (PH-11). Each user reads and dismisses only their own. */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class NotificationService {
    NotificationRepository notificationRepository;
    AccountStudentRepository accountStudentRepository;
    CurrentUserProvider currentUserProvider;
    Clock clock;

    /** Sends the alert to every FAMILY account linked to the student. Returns how many accounts got it. */
    @Transactional
    public int notifyFamilies(String studentId, NotificationType type, String title, String message, String sessionId) {
        return notifyFamilies(studentId, type, title, message, sessionId, null);
    }

    /** The same, pointing at an invoice (phase 4). */
    @Transactional
    public int notifyFamilies(String studentId, NotificationType type, String title, String message, String sessionId,
                              String invoiceId) {
        int sent = 0;
        for (AccountStudent link : accountStudentRepository.findByStudentId(studentId)) {
            notificationRepository.save(Notification.builder()
                    .userId(link.getUser().getId())
                    .type(type)
                    .title(title)
                    .message(message)
                    .studentId(studentId)
                    .sessionId(sessionId)
                    .invoiceId(invoiceId)
                    .createdAt(clock.instant())
                    .build());
            sent++;
        }
        return sent;
    }

    @Transactional(readOnly = true)
    public PageDTO<NotificationDTO> getMine(Pageable pageable) {
        String userId = currentUserProvider.getCurrentUser().getId();
        return PageDTO.of(notificationRepository.findByUserIdOrderByCreatedAtDescIdDesc(userId, pageable),
                NotificationDTO::of);
    }

    @Transactional(readOnly = true)
    public long countUnread() {
        return notificationRepository.countByUserIdAndReadAtIsNull(currentUserProvider.getCurrentUser().getId());
    }

    @Transactional
    public NotificationDTO markRead(Long id) {
        Notification n = notificationRepository.findByIdAndUserId(id, currentUserProvider.getCurrentUser().getId())
                .orElseThrow(() -> new AppException(ErrorCode.NOTIFICATION_NOT_FOUND));
        if (n.getReadAt() == null) {
            n.setReadAt(clock.instant());
            notificationRepository.save(n);
        }
        return NotificationDTO.of(n);
    }

    @Transactional
    public void markAllRead() {
        notificationRepository.markAllRead(currentUserProvider.getCurrentUser().getId(), clock.instant());
    }
}
