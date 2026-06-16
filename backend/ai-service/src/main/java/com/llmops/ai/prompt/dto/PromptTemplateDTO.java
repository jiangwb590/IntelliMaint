package com.llmops.ai.prompt.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Prompt模板DTO
 */
@Data
@Builder
public class PromptTemplateDTO {

    private UUID id;
    private UUID workspaceId;
    private UUID appId;
    private String promptKey;
    private String name;
    private String description;
    private String currentVersion;
    private String status;
    private Map<String, Object> tags;
    private String category;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedAt;

    // 版本统计
    private Integer versionCount;
    private PromptVersionDTO latestVersion;
}
