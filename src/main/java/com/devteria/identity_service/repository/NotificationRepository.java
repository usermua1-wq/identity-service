package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    Page<Notification> findByUserIdOrderByCreatedAtDescIdDesc(String userId, Pageable pageable);

    List<Notification> findByUserId(String userId);

    long countByUserIdAndReadAtIsNull(String userId);

    Optional<Notification> findByIdAndUserId(Long id, String userId);

    @Modifying
    @Query("update Notification n set n.readAt = :now where n.userId = :userId and n.readAt is null")
    int markAllRead(String userId, Instant now);

    @Modifying
    @Query("update Notification n set n.readAt = :now where n.userId = :userId and n.announcementId = :announcementId and n.readAt is null")
    int markAnnouncementRead(String userId, String announcementId, Instant now);
}
