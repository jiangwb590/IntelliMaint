package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * 知识库DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KnowledgeBaseDTO {

    private UUID id;
    private UUID workspaceId;
    private String name;
    private String nameEn;
    private String description;
    private String iconUrl;
    private String icon;  // 前端兼容字段，与 iconUrl 相同
    private String embeddingModel;
    private Integer documentCount;
    private Integer chunkCount;
    private String status;
    private Map<String, Object> settings;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String createdBy;
}
