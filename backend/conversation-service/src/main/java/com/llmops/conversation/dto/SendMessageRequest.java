package com.llmops.conversation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Map;
import java.util.UUID;

/**
 * 发送消息请求
 */
@Data
public class SendMessageRequest {

    @NotNull(message = "会话ID不能为空")
    private UUID conversationId;

    @NotBlank(message = "消息内容不能为空")
    private String content;

    private UUID parentMessageId;

    private Map<String, Object> extraInfo;

    private Boolean stream = false;
}
