package com.llmops.ai.prompt.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Prompt版本DTO
 */
@Data
@Builder
public class PromptVersionDTO {

    private UUID id;
    private UUID templateId;
    private String version;
    private String content;
    private String systemPrompt;
    private Map<String, Object> variables;
    private Map<String, Object> fewShotExamples;
    private Map<String, Object> modelConfig;
    private String status;
    private Boolean isDefault;
    private Integer trafficPercentage;
    private String changeLog;
    private Map<String, Object> metrics;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
