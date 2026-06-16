package com.llmops.conversation.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 会话DTO
 */
@Data
public class ConversationDTO {

    private UUID id;
    private UUID userId;
    private UUID workspaceId;
    private UUID appId;
    private String title;
    private String modelName;
    private Integer messageCount;
    private Long tokenUsage;
    private Boolean isPinned;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastMessageAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
