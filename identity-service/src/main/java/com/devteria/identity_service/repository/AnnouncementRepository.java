package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.Announcement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface AnnouncementRepository extends JpaRepository<Announcement, String> {
    @Query("""
            select a from Announcement a
            where a.status = com.devteria.identity_service.enums.AnnouncementStatus.SCHEDULED and a.scheduledAt <= :now
            order by a.scheduledAt
            """)
    List<Announcement> findDue(Instant now);

    @Query(value = "select a from Announcement a join fetch a.sender order by a.createdAt desc",
            countQuery = "select count(a) from Announcement a")
    Page<Announcement> findAllNewestFirst(Pageable pageable);

    @Query(value = "select a from Announcement a join fetch a.sender s where s.id = :senderId order by a.createdAt desc",
            countQuery = "select count(a) from Announcement a where a.sender.id = :senderId")
    Page<Announcement> findBySender(String senderId, Pageable pageable);
}
