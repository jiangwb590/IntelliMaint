package com.llmops.conversation.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

/**
 * 创建会话请求
 */
@Data
public class CreateConversationRequest {

    @NotNull(message = "应用ID不能为空")
    private UUID appId;

    private String title;

    private String modelName;

    private UUID workspaceId;
}
