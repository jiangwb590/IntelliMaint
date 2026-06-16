package com.llmops.workflow.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 更新工作流请求
 */
@Data
public class UpdateWorkflowRequest {

    @Size(max = 100, message = "工作流名称长度不能超过100")
    private String name;

    @Size(max = 1000, message = "描述长度不能超过1000")
    private String description;

    private String iconUrl;

    private WorkflowDefinition definition; // 工作流定义（节点和边）
}
