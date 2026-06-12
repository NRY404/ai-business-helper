package com.ainxy.aibusinesshelper.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatResponse {

    private String sessionId;

    private String messageId;

    private String content;

    private String messageType;

    private LocalDateTime createdAt;

    private Boolean success;

    private String errorMessage;
}