package com.llmops.conversation.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

/**
 * 消息反馈请求
 */
@Data
public class MessageFeedbackRequest {

    @NotNull(message = "消息ID不能为空")
    private UUID messageId;

    @Min(value = -1, message = "反馈值只能是-1或1")
    @Max(value = 1, message = "反馈值只能是-1或1")
    private Integer feedback;

    private String reason;
}
