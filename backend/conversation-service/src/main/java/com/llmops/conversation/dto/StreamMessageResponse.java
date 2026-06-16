package com.llmops.conversation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * 流式消息响应
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StreamMessageResponse {

    public enum EventType {
        START,      // 开始生成
        CONTENT,    // 内容块
        TOOL_CALL,  // 工具调用
        END,        // 完成
        ERROR       // 错误
    }

    private EventType event;
    private UUID messageId;
    private String content;
    private String modelName;
    private Integer inputTokens;
    private Integer outputTokens;
    private String errorMessage;
    private Long timestamp;
}
