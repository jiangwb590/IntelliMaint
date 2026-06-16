package com.llmops.ai.prompt.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.Map;

/**
 * 创建新版本请求
 */
@Data
public class CreateVersionRequest {

    @NotBlank(message = "Prompt内容不能为空")
    private String content;

    private String systemPrompt;

    private Map<String, Object> variables;

    private Map<String, Object> fewShotExamples;

    private Map<String, Object> modelConfig;

    private String changeLog;

    private Boolean setAsDefault = false;
}
