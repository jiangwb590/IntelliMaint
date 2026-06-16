package com.llmops.ai.prompt.dto;

import lombok.Builder;
import lombok.Data;

import java.util.Map;
import java.util.UUID;

/**
 * 渲染Prompt响应
 */
@Data
@Builder
public class RenderPromptResponse {

    private UUID templateId;
    private String templateName;
    private String version;

    private String renderedContent;
    private String systemPrompt;

    private Map<String, Object> modelConfig;

    private Map<String, Object> usedVariables;

    private Boolean success;
    private String errorMessage;
}
