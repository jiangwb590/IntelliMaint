package com.llmops.conversation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

/**
 * 生成建议问题请求
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SuggestedQuestionsRequest {

    /**
     * 应用ID
     */
    private UUID appId;

    /**
     * 会话ID
     */
    private UUID conversationId;

    /**
     * 最近的用户消息
     */
    private String lastUserMessage;

    /**
     * 最近的AI回复
     */
    private String lastAssistantMessage;

    /**
     * 对话历史（可选）
     */
    private List<ChatMessage> history;

    /**
     * 聊天消息
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatMessage {
        private String role;
        private String content;
    }
}
