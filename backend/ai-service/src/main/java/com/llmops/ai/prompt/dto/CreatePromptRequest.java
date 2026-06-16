package com.llmops.ai.prompt.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Map;
import java.util.UUID;

/**
 * 创建Prompt请求
 */
@Data
public class CreatePromptRequest {

    @NotBlank(message = "Prompt key不能为空")
    private String promptKey;

    @NotBlank(message = "名称不能为空")
    private String name;

    private String description;

    private UUID appId;

    private String category = "user";

    private Map<String, Object> tags;

    // 初始版本内容
    @NotBlank(message = "Prompt内容不能为空")
    private String content;

    private String systemPrompt;

    private Map<String, Object> variables;

    private Map<String, Object> fewShotExamples;

    private Map<String, Object> modelConfig;

    private String changeLog = "Initial version";
}
