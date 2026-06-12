package com.ainxy.aibusinesshelper.service;

import com.ainxy.aibusinesshelper.dto.response.SessionResponse;
import com.ainxy.aibusinesshelper.entity.ChatSession;
import com.ainxy.aibusinesshelper.repository.ChatSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SessionService {

    private final ChatSessionRepository chatSessionRepository;

    @Transactional
    public ChatSession createSession(String userId, String userName) {
        ChatSession session = ChatSession.builder()
                .sessionId(UUID.randomUUID().toString())
                .userId(userId)
                .userName(userName)
                .title("新会话")
                .status("ACTIVE")
                .deleted(false)
                .build();
        
        ChatSession saved = chatSessionRepository.save(session);
        log.info("Created new chat session: sessionId={}, userId={}", saved.getSessionId(), userId);
        return saved;
    }

    @Transactional(readOnly = true)
    public ChatSession getSession(String sessionId) {
        return chatSessionRepository.findBySessionIdAndDeletedFalse(sessionId)
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> listSessions(String userId) {
        return chatSessionRepository.findByUserIdAndDeletedFalseOrderByUpdatedAtDesc(userId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public void updateSessionTitle(String sessionId, String title) {
        ChatSession session = getSession(sessionId);
        if (session != null) {
            session.setTitle(title);
            chatSessionRepository.save(session);
            log.info("Updated session title: sessionId={}, title={}", sessionId, title);
        }
    }

    @Transactional
    public void deleteSession(String sessionId) {
        ChatSession session = getSession(sessionId);
        if (session != null) {
            session.setDeleted(true);
            chatSessionRepository.save(session);
            log.info("Deleted session: sessionId={}", sessionId);
        }
    }

    @Transactional
    public void deleteAllSessions(String userId) {
        List<ChatSession> sessions = chatSessionRepository.findByUserIdAndDeletedFalseOrderByUpdatedAtDesc(userId);
        sessions.forEach(session -> {
            session.setDeleted(true);
            chatSessionRepository.save(session);
        });
        log.info("Deleted all sessions for user: userId={}", userId);
    }

    private SessionResponse toResponse(ChatSession session) {
        return SessionResponse.builder()
                .sessionId(session.getSessionId())
                .userId(session.getUserId())
                .userName(session.getUserName())
                .title(session.getTitle())
                .status(session.getStatus())
                .createdAt(session.getCreatedAt())
                .updatedAt(session.getUpdatedAt())
                .build();
    }
}