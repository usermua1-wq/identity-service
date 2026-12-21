package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.response.NotificationDTO;
import com.devteria.identity_service.dto.response.PageDTO;
import com.devteria.identity_service.entity.AccountStudent;
import com.devteria.identity_service.entity.Notification;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.NotificationType;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.AccountStudentRepository;
import com.devteria.identity_service.repository.AnnouncementRecipientRepository;
import com.devteria.identity_service.repository.NotificationRepository;
import com.devteria.identity_service.security.CurrentUserProvider;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/**
 * The notification center (PH-09, PH-11): every alert and announcement for a user goes through here. Each user reads
 * and dismisses only their own. Users with an email address also get it by email (NotificationMailer, after commit,
 * when app.mail.enabled).
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class NotificationService {
    NotificationRepository notificationRepository;
    AccountStudentRepository accountStudentRepository;
    AnnouncementRecipientRepository announcementRecipientRepository;
    CurrentUserProvider currentUserProvider;
    ApplicationEventPublisher events;
    Clock clock;

    /** What NotificationMailer sends once the transaction commits. */
    public record Created(String email, String title, String message) {
    }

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
            notify(Notification.builder()
                    .userId(link.getUser().getId())
                    .type(type)
                    .title(title)
                    .message(message)
                    .studentId(studentId)
                    .sessionId(sessionId)
                    .invoiceId(invoiceId), link.getUser());
            sent++;
        }
        return sent;
    }

    /** Phase 6: one announcement to one account. */
    @Transactional
    public void notifyAnnouncement(User user, String announcementId, String title, String message) {
        notify(Notification.builder()
                .userId(user.getId())
                .type(NotificationType.ANNOUNCEMENT)
                .title(title)
                .message(message)
                .announcementId(announcementId), user);
    }

    private void notify(Notification.NotificationBuilder builder, User user) {
        notificationRepository.save(builder.createdAt(clock.instant()).build());
        if (user.getEmail() != null && !user.getEmail().isBlank()) {
            Notification n = builder.build();
            events.publishEvent(new Created(user.getEmail(), n.getTitle(), n.getMessage()));
        }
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

    /** Reading an announcement's notification counts as reading the announcement (AD-11 read rate). */
    @Transactional
    public NotificationDTO markRead(Long id) {
        String userId = currentUserProvider.getCurrentUser().getId();
        Notification n = notificationRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new AppException(ErrorCode.NOTIFICATION_NOT_FOUND));
        if (n.getReadAt() == null) {
            n.setReadAt(clock.instant());
            notificationRepository.save(n);
        }
        if (n.getAnnouncementId() != null) {
            announcementRecipientRepository.markRead(n.getAnnouncementId(), userId, clock.instant());
        }
        return NotificationDTO.of(n);
    }

    @Transactional
    public void markAllRead() {
        String userId = currentUserProvider.getCurrentUser().getId();
        notificationRepository.markAllRead(userId, clock.instant());
        announcementRecipientRepository.markAllRead(userId, clock.instant());
    }

    /** Marks the notification of an announcement read (when it is read or acknowledged on its own screen). */
    @Transactional
    public void markAnnouncementRead(String userId, String announcementId) {
        notificationRepository.markAnnouncementRead(userId, announcementId, clock.instant());
    }
}
