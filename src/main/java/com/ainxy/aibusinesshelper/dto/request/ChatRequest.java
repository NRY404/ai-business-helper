package com.ainxy.aibusinesshelper.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatRequest {

    @NotBlank(message = "消息内容不能为空")
    private String content;

    private String sessionId;

    private String userId;

    private String userName;

    private Boolean useKnowledge;

    private String context;
}