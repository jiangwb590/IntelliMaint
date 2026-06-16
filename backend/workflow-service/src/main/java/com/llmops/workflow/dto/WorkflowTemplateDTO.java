package com.llmops.workflow.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * 工作流模板 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowTemplateDTO {

    private UUID id;
    private String name;
    private String description;
    private String icon;
    private String category;
    private String[] tags;
    private Integer nodeCount;
    private Boolean isPublic;
    private UUID createdBy;
    private String createdByName;
    private Integer useCount;
    private Integer likeCount;
    private Integer sortOrder;
    private String status;
    private Map<String, Object> metadata;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // 故障工作流模板扩展字段
    private String faultType;
    private String severity;
    private Boolean autoTrigger;
    private Integer version;
    private Boolean enabled;
    private UUID workspaceId;

    /**
     * 工作流定义（仅在获取详情时返回）
     * 兼容旧字段名 workflowDefinition
     */
    @JsonAlias("workflowDefinition")
    private WorkflowDefinition definition;
}
