package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, String> {
    Optional<Conversation> findByFamilyIdAndStaffId(String familyId, String staffId);

    @Query("""
            select c from Conversation c join fetch c.family join fetch c.staff
            where c.family.id = :userId or c.staff.id = :userId
            order by coalesce(c.lastMessageAt, c.createdAt) desc
            """)
    List<Conversation> findForUser(String userId);
}
