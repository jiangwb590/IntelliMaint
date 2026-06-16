package com.llmops.conversation.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.llmops.conversation.entity.Message;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * 消息DTO
 */
@Data
public class MessageDTO {

    private UUID id;
    private UUID conversationId;
    private UUID parentMessageId;
    private Message.MessageRole role;
    private String content;
    private Map<String, Object> extraInfo;
    private String modelName;
    private Integer inputTokens;
    private Integer outputTokens;
    private Message.MessageStatus status;
    private String errorMessage;
    private Integer feedback;
    private String feedbackReason;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
