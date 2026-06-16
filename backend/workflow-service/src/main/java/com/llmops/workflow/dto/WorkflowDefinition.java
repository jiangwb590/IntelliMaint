package com.llmops.workflow.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 工作流定义
 */
@Data
public class WorkflowDefinition {

    /**
     * 工作流节点列表
     */
    private List<WorkflowNode> nodes;

    /**
     * 工作流连接列表
     */
    private List<WorkflowEdge> edges;

    /**
     * 工作流变量定义
     */
    private Map<String, VariableDefinition> variables;

    /**
     * 变量定义
     */
    @Data
    public static class VariableDefinition {
        private String name;
        private String type;
        private String description;
        private Object defaultValue;
        private Boolean required;
    }
}
