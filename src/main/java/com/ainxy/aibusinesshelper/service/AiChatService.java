package com.ainxy.aibusinesshelper.service;

import com.ainxy.aibusinesshelper.dto.response.ChatResponse;
import com.ainxy.aibusinesshelper.entity.ChatMessage;
import com.ainxy.aibusinesshelper.entity.ChatSession;
import com.ainxy.aibusinesshelper.repository.ChatMessageRepository;
import com.ainxy.aibusinesshelper.util.SensitiveDataDesensitizer;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessageType;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.StreamingChatLanguageModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiChatService {

    private final ChatLanguageModel chatLanguageModel;
    private final SessionService sessionService;
    private final ChatMessageRepository chatMessageRepository;
    private final SensitiveDataDesensitizer desensitizer;

    @Value("${ai.model.temperature:0.7}")
    private double temperature;

    @Value("${ai.model.max-tokens:4096}")
    private int maxTokens;

    private static final String FALLBACK_RESPONSE = "AI 助手正忙，请稍后再试";

    @Transactional
    @CircuitBreaker(name = "aiService", fallbackMethod = "fallbackChat")
    @Retry(name = "aiService")
    public ChatResponse chat(String sessionId, String userId, String userName, String content) {
        log.info("Starting chat request: sessionId={}, userId={}", sessionId, userId);

        ChatSession session = ensureSession(sessionId, userId, userName);
        
        String desensitizedContent = desensitizer.desensitize(content);
        
        saveUserMessage(session.getSessionId(), userId, desensitizedContent);

        List<dev.langchain4j.data.message.ChatMessage> messages = buildMessageHistory(session.getSessionId());
        
        String responseContent = chatLanguageModel.generate(messages);
        
        String responseId = UUID.randomUUID().toString();
        saveAiMessage(session.getSessionId(), userId, responseContent, responseId);
        
        log.info("Chat completed: sessionId={}, messageId={}", session.getSessionId(), responseId);

        return ChatResponse.builder()
                .sessionId(session.getSessionId())
                .messageId(responseId)
                .content(responseContent)
                .messageType("AI")
                .createdAt(LocalDateTime.now())
                .success(true)
                .build();
    }

    @Transactional
    @CircuitBreaker(name = "aiService", fallbackMethod = "fallbackStreamChat")
    @Retry(name = "aiService")
    public void streamChat(String sessionId, String userId, String userName, String content, SseEmitter emitter) {
        log.info("Starting streaming chat request: sessionId={}, userId={}", sessionId, userId);

        ChatSession session = ensureSession(sessionId, userId, userName);
        
        String desensitizedContent = desensitizer.desensitize(content);
        
        saveUserMessage(session.getSessionId(), userId, desensitizedContent);

        List<dev.langchain4j.data.message.ChatMessage> messages = buildMessageHistory(session.getSessionId());
        
        String responseId = UUID.randomUUID().toString();
        
        try {
            StreamingChatLanguageModel streamingModel = OpenAiStreamingChatModel.builder()
                    .baseUrl(chatLanguageModel.toString())
                    .modelName("qwen-max")
                    .temperature(temperature)
                    .maxTokens(maxTokens)
                    .build();

            StringBuilder fullResponse = new StringBuilder();
            
            streamingModel.generate(messages, token -> {
                try {
                    fullResponse.append(token);
                    emitter.send(SseEmitter.event()
                            .name("message")
                            .data(token));
                } catch (IOException e) {
                    log.error("Error sending SSE event", e);
                    emitter.completeWithError(e);
                }
            });

            emitter.send(SseEmitter.event()
                    .name("complete")
                    .data("END_OF_STREAM"));
            
            saveAiMessage(session.getSessionId(), userId, fullResponse.toString(), responseId);
            
            emitter.complete();
            log.info("Streaming chat completed: sessionId={}, messageId={}", session.getSessionId(), responseId);
            
        } catch (Exception e) {
            log.error("Streaming chat failed", e);
            emitter.completeWithError(e);
        }
    }

    @Transactional
    public void saveUserMessage(String sessionId, String userId, String content) {
        ChatMessage message = ChatMessage.builder()
                .sessionId(sessionId)
                .messageId(UUID.randomUUID().toString())
                .userId(userId)
                .messageType("USER")
                .content(content)
                .deleted(false)
                .build();
        
        chatMessageRepository.save(message);
        log.debug("Saved user message: sessionId={}, messageId={}", sessionId, message.getMessageId());
    }

    @Transactional
    public void saveAiMessage(String sessionId, String userId, String content, String messageId) {
        ChatMessage message = ChatMessage.builder()
                .sessionId(sessionId)
                .messageId(messageId)
                .userId(userId)
                .messageType("AI")
                .content(content)
                .deleted(false)
                .build();
        
        chatMessageRepository.save(message);
        log.debug("Saved AI message: sessionId={}, messageId={}", sessionId, messageId);
    }

    @Transactional(readOnly = true)
    public List<ChatMessage> getMessages(String sessionId) {
        return chatMessageRepository.findBySessionIdAndDeletedFalseOrderByCreatedAtAsc(sessionId);
    }

    private ChatSession ensureSession(String sessionId, String userId, String userName) {
        if (sessionId == null || sessionId.isEmpty()) {
            return sessionService.createSession(userId, userName);
        }
        
        ChatSession session = sessionService.getSession(sessionId);
        if (session == null) {
            return sessionService.createSession(userId, userName);
        }
        
        return session;
    }

    private List<dev.langchain4j.data.message.ChatMessage> buildMessageHistory(String sessionId) {
        List<ChatMessage> messages = getMessages(sessionId);
        
        return messages.stream()
                .map(msg -> {
                    if ("USER".equals(msg.getMessageType())) {
                        return UserMessage.from(msg.getContent());
                    } else {
                        return AiMessage.from(msg.getContent());
                    }
                })
                .collect(Collectors.toList());
    }

    public ChatResponse fallbackChat(String sessionId, String userId, String userName, String content, Throwable throwable) {
        log.error("Fallback triggered for chat: {}", throwable.getMessage());
        return ChatResponse.builder()
                .sessionId(sessionId)
                .content(FALLBACK_RESPONSE)
                .messageType("AI")
                .createdAt(LocalDateTime.now())
                .success(false)
                .errorMessage(FALLBACK_RESPONSE)
                .build();
    }

    public void fallbackStreamChat(String sessionId, String userId, String userName, String content, SseEmitter emitter, Throwable throwable) {
        log.error("Fallback triggered for streaming chat: {}", throwable.getMessage());
        try {
            emitter.send(SseEmitter.event()
                    .name("message")
                    .data(FALLBACK_RESPONSE));
            emitter.send(SseEmitter.event()
                    .name("complete")
                    .data("END_OF_STREAM"));
            emitter.complete();
        } catch (IOException e) {
            log.error("Error sending fallback response", e);
        }
    }
}