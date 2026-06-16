package com.llmops.analytics.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 对话统计DTO
 */
@Data
@Builder
public class ConversationStatsDTO {

    /** 总对话数 */
    private Long totalConversations;

    /** 总消息数 */
    private Long totalMessages;

    /** 平均每对话消息数 */
    private Double avgMessagesPerConversation;

    /** 平均响应时间(毫秒) */
    private Long avgResponseTimeMs;

    /** 总输入Token数 */
    private Long totalInputTokens;

    /** 总输出Token数 */
    private Long totalOutputTokens;

    /** 总Token数 */
    private Long totalTokens;
}