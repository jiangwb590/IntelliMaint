package com.llmops.conversation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 长期记忆DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LongTermMemoryDTO {

    private UUID id;
    private UUID appId;
    private UUID conversationId;
    private String memoryType;
    private String content;
    private Double importanceScore;
    private List<UUID> sourceMessageIds;
    private List<String> keywords;
    private Integer accessCount;
    private LocalDateTime lastUsedAt;
    private LocalDateTime expiresAt;
    private Boolean isActive;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * 记忆类型枚举
     */
    public static final String TYPE_SUMMARY = "summary";      // 对话摘要
    public static final String TYPE_FACT = "fact";            // 关键事实
    public static final String TYPE_PREFERENCE = "preference"; // 用户偏好
    public static final String TYPE_EVENT = "event";          // 重要事件
}
