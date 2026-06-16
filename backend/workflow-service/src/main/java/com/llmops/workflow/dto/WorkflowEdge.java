package com.llmops.workflow.dto;

import lombok.Data;

/**
 * 工作流连接定义
 */
@Data
public class WorkflowEdge {

    /**
     * 连接ID
     */
    private String id;

    /**
     * 源节点ID
     */
    private String source;

    /**
     * 源节点输出句柄ID（可选，用于多输出节点）
     */
    private String sourceHandle;

    /**
     * 目标节点ID
     */
    private String target;

    /**
     * 目标节点输入句柄ID（可选）
     */
    private String targetHandle;

    /**
     * 连接条件（用于条件分支）
     */
    private String condition;

    /**
     * 连接类型：default-默认，condition-条件分支
     */
    private String type = "default";
}
