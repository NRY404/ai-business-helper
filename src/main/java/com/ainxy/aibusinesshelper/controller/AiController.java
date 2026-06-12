package com.ainxy.aibusinesshelper.controller;

import com.ainxy.aibusinesshelper.dto.request.ChatRequest;
import com.ainxy.aibusinesshelper.dto.response.ChatResponse;
import com.ainxy.aibusinesshelper.dto.response.SessionResponse;
import com.ainxy.aibusinesshelper.service.AiChatService;
import com.ainxy.aibusinesshelper.service.RateLimitService;
import com.ainxy.aibusinesshelper.service.SessionService;
import com.ainxy.aibusinesshelper.util.JwtUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiChatService aiChatService;
    private final SessionService sessionService;
    private final RateLimitService rateLimitService;
    private final JwtUtil jwtUtil;

    @PostMapping("/chat")
    public ResponseEntity<?> chat(@Valid @RequestBody ChatRequest request,
                                  @RequestHeader(value = "Authorization", required = false) String authorization) {
        String userId = extractUserId(authorization, request.getUserId());
        
        if (!rateLimitService.tryAcquireWithBurst(userId)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body("请求过于频繁，请稍后再试");
        }

        ChatResponse response = aiChatService.chat(
                request.getSessionId(),
                userId,
                request.getUserName(),
                request.getContent()
        );
        
        return ResponseEntity.ok(response);
    }

    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamChat(@Valid @RequestBody ChatRequest request,
                                  @RequestHeader(value = "Authorization", required = false) String authorization) {
        String userId = extractUserId(authorization, request.getUserId());
        
        if (!rateLimitService.tryAcquireWithBurst(userId)) {
            SseEmitter emitter = new SseEmitter(300000L);
            try {
                emitter.send(SseEmitter.event()
                        .name("error")
                        .data("请求过于频繁，请稍后再试"));
                emitter.complete();
            } catch (Exception e) {
                emitter.completeWithError(e);
            }
            return emitter;
        }

        SseEmitter emitter = new SseEmitter(300000L);
        
        aiChatService.streamChat(
                request.getSessionId(),
                userId,
                request.getUserName(),
                request.getContent(),
                emitter
        );
        
        return emitter;
    }

    @GetMapping("/sessions")
    public ResponseEntity<List<SessionResponse>> listSessions(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(value = "userId", required = false) String userId) {
        
        String effectiveUserId = extractUserId(authorization, userId);
        List<SessionResponse> sessions = sessionService.listSessions(effectiveUserId);
        
        return ResponseEntity.ok(sessions);
    }

    @GetMapping("/sessions/{sessionId}")
    public ResponseEntity<SessionResponse> getSession(@PathVariable String sessionId) {
        return sessionService.getSession(sessionId) != null 
                ? ResponseEntity.ok(SessionResponse.builder()
                        .sessionId(sessionId)
                        .build())
                : ResponseEntity.notFound().build();
    }

    @PutMapping("/sessions/{sessionId}/title")
    public ResponseEntity<Void> updateSessionTitle(
            @PathVariable String sessionId,
            @RequestParam String title) {
        
        sessionService.updateSessionTitle(sessionId, title);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<Void> deleteSession(@PathVariable String sessionId) {
        sessionService.deleteSession(sessionId);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/sessions")
    public ResponseEntity<Void> deleteAllSessions(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(value = "userId", required = false) String userId) {
        
        String effectiveUserId = extractUserId(authorization, userId);
        sessionService.deleteAllSessions(effectiveUserId);
        return ResponseEntity.ok().build();
    }

    private String extractUserId(String authorization, String requestUserId) {
        if (authorization != null && authorization.startsWith("Bearer ")) {
            String token = authorization.substring(7);
            String userId = jwtUtil.extractUserId(token);
            if (userId != null) {
                return userId;
            }
        }
        
        if (requestUserId != null && !requestUserId.isEmpty()) {
            return requestUserId;
        }
        
        return "anonymous";
    }
}