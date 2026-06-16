package com.llmops.workflow.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 工作流 DTO
 */
@Data
@Builder
public class WorkflowDTO {

    private UUID id;
    private UUID workspaceId;
    private String name;
    private String nameEn;
    private String description;
    private String iconUrl;
    private String status;
    private Integer nodeCount;
    private WorkflowDefinition definition;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private UUID createdBy;
    private UUID updatedBy;
}