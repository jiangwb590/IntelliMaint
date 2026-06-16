package com.llmops.conversation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 调试对话请求
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DebugChatRequest {

    /**
     * 应用ID
     */
    private UUID appId;

    /**
     * 会话ID（可选，不传则自动创建新会话）
     */
    private UUID conversationId;

    /**
     * 用户消息内容
     */
    private String content;

    /**
     * 系统提示词（可选）
     */
    private String systemPrompt;

    /**
     * 模型名称
     */
    private String model;

    /**
     * 温度参数
     */
    private Double temperature;

    /**
     * 最大Token数
     */
    private Integer maxTokens;

    /**
     * 历史消息（可选，用于临时对话）
     */
    private List<MessageItem> history;

    /**
     * 是否启用长期记忆
     */
    private Boolean enableLongTermMemory;

    /**
     * 内容审查配置
     */
    private Map<String, Object> contentReview;

    /**
     * 智能体编排ID（可选，如果设置则使用多智能体执行）
     */
    private UUID agentOrchestrationId;

    /**
     * 知识库ID列表（可选，用于RAG检索增强）
     */
    private List<UUID> knowledgeBaseIds;

    /**
     * 消息项
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MessageItem {
        private String role;
        private String content;
    }
}
