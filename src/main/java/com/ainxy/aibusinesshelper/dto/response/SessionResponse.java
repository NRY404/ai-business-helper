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
public class SessionResponse {

    private String sessionId;

    private String userId;

    private String userName;

    private String title;

    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}