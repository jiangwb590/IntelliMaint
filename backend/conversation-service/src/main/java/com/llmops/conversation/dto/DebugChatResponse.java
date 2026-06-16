package com.llmops.conversation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * 调试对话响应
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DebugChatResponse {

    /**
     * 会话ID
     */
    private UUID conversationId;

    /**
     * 用户消息ID
     */
    private UUID userMessageId;

    /**
     * AI响应消息ID
     */
    private UUID assistantMessageId;

    /**
     * AI响应内容
     */
    private String content;

    /**
     * 使用的模型
     */
    private String model;

    /**
     * 输入Token数
     */
    private Integer inputTokens;

    /**
     * 输出Token数
     */
    private Integer outputTokens;

    /**
     * 是否生成了长期记忆
     */
    private Boolean memoryGenerated;
}
