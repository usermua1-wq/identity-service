package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.AnnouncementRecipient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AnnouncementRecipientRepository extends JpaRepository<AnnouncementRecipient, String> {
    @Query("select r from AnnouncementRecipient r join fetch r.user where r.announcement.id = :announcementId")
    List<AnnouncementRecipient> findByAnnouncementId(String announcementId);

    Optional<AnnouncementRecipient> findByAnnouncementIdAndUserId(String announcementId, String userId);

    @Query(value = """
            select r from AnnouncementRecipient r join fetch r.announcement a join fetch a.sender
            where r.user.id = :userId order by a.sentAt desc
            """, countQuery = "select count(r) from AnnouncementRecipient r where r.user.id = :userId")
    Page<AnnouncementRecipient> findForUser(String userId, Pageable pageable);

    /** announcement id, recipients, read, acknowledged. */
    @Query("""
            select r.announcement.id, count(r), count(r.readAt), count(r.ackAt) from AnnouncementRecipient r
            where r.announcement.id in :ids group by r.announcement.id
            """)
    List<Object[]> stats(Collection<String> ids);

    @Modifying
    @Query("""
            update AnnouncementRecipient r set r.readAt = :now
            where r.announcement.id = :announcementId and r.user.id = :userId and r.readAt is null
            """)
    int markRead(String announcementId, String userId, Instant now);

    @Modifying
    @Query("update AnnouncementRecipient r set r.readAt = :now where r.user.id = :userId and r.readAt is null")
    int markAllRead(String userId, Instant now);
}
