package com.llmops.ai.prompt.dto;

import lombok.Data;

import java.util.Map;
import java.util.UUID;

/**
 * 渲染Prompt请求
 */
@Data
public class RenderPromptRequest {

    private UUID templateId;

    private String version; // 如果为空，使用默认版本

    private Map<String, Object> variables;

    private Boolean includeSystemPrompt = true;
}
