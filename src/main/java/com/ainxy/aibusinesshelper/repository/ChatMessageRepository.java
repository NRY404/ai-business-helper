package com.ainxy.aibusinesshelper.repository;

import com.ainxy.aibusinesshelper.entity.ChatMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    Optional<ChatMessage> findByMessageIdAndDeletedFalse(String messageId);

    Optional<ChatMessage> findByMessageId(String messageId);

    List<ChatMessage> findBySessionIdAndDeletedFalseOrderByCreatedAtAsc(String sessionId);

    List<ChatMessage> findBySessionIdOrderByCreatedAtAsc(String sessionId);

    @Query("SELECT cm FROM ChatMessage cm WHERE cm.sessionId = :sessionId AND cm.deleted = false ORDER BY cm.createdAt DESC LIMIT :limit")
    List<ChatMessage> findRecentBySessionId(@Param("sessionId") String sessionId, @Param("limit") int limit);

    Page<ChatMessage> findBySessionIdAndDeletedFalseOrderByCreatedAtDesc(String sessionId, Pageable pageable);

    int countBySessionIdAndDeletedFalse(String sessionId);

    int countBySessionIdAndMessageTypeAndDeletedFalse(String sessionId, String messageType);

    void deleteBySessionIdAndDeletedFalse(String sessionId);
}