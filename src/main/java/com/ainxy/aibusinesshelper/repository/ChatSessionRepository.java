package com.ainxy.aibusinesshelper.repository;

import com.ainxy.aibusinesshelper.entity.ChatSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChatSessionRepository extends JpaRepository<ChatSession, Long> {

    Optional<ChatSession> findBySessionIdAndDeletedFalse(String sessionId);

    Optional<ChatSession> findBySessionId(String sessionId);

    List<ChatSession> findByUserIdAndDeletedFalseOrderByUpdatedAtDesc(String userId);

    List<ChatSession> findByUserIdOrderByUpdatedAtDesc(String userId);

    @Query("SELECT cs FROM ChatSession cs WHERE cs.userId = :userId AND cs.deleted = false ORDER BY cs.updatedAt DESC LIMIT :limit")
    List<ChatSession> findRecentByUserId(@Param("userId") String userId, @Param("limit") int limit);

    int countByUserIdAndDeletedFalse(String userId);

    boolean existsBySessionId(String sessionId);
}