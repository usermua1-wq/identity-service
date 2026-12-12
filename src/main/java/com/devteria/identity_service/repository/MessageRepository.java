package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MessageRepository extends JpaRepository<Message, Long> {
    /** Newest first; the client reverses a page to show it. */
    @Query(value = "select m from Message m join fetch m.sender where m.conversation.id = :conversationId order by m.id desc",
            countQuery = "select count(m) from Message m where m.conversation.id = :conversationId")
    Page<Message> findPage(String conversationId, Pageable pageable);

    Optional<Message> findFirstByConversationIdOrderByIdDesc(String conversationId);

    @Modifying
    @Query("""
            update Message m set m.readAt = :now
            where m.conversation.id = :conversationId and m.sender.id <> :readerId and m.readAt is null
            """)
    int markRead(String conversationId, String readerId, Instant now);

    /** conversation id, unread messages from the other member. */
    @Query("""
            select m.conversation.id, count(m) from Message m
            where m.conversation.id in :ids and m.sender.id <> :userId and m.readAt is null
            group by m.conversation.id
            """)
    List<Object[]> unreadByConversation(Collection<String> ids, String userId);

    @Query("""
            select count(m) from Message m
            where (m.conversation.family.id = :userId or m.conversation.staff.id = :userId)
              and m.sender.id <> :userId and m.readAt is null
            """)
    long countUnread(String userId);
}
