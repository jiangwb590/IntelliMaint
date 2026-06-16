package com.llmops.workflow.dto;

import lombok.Data;

import java.util.Map;

/**
 * 工作流节点定义
 */
@Data
public class WorkflowNode {

    /**
     * 节点ID（唯一标识）
     */
    private String id;

    /**
     * 节点类型
     * start: 开始节点
     * end: 结束节点
     * llm: 大模型节点
     * knowledge: 知识库检索节点
     * tool: 工具调用节点
     * condition: 条件判断节点
     * code: 代码执行节点
     * http: HTTP请求节点
     */
    private String type;

    /**
     * 节点名称
     */
    private String name;

    /**
     * 节点描述
     */
    private String description;

    /**
     * 节点位置（用于前端画布显示）
     */
    private Position position;

    /**
     * 节点配置参数
     */
    private Map<String, Object> config;

    /**
     * 节点数据（包含配置和其他信息）
     */
    private Map<String, Object> data;

    /**
     * 节点输入定义
     */
    private Map<String, InputDefinition> inputs;

    /**
     * 节点输出定义
     */
    private Map<String, OutputDefinition> outputs;

    /**
     * 位置坐标
     */
    @Data
    public static class Position {
        private Double x;
        private Double y;
    }

    /**
     * 输入定义
     */
    @Data
    public static class InputDefinition {
        private String name;
        private String type;
        private String description;
        private Object defaultValue;
        private String source; // 来源：可以是常量或上游节点输出引用
        private Boolean required;
    }

    /**
     * 输出定义
     */
    @Data
    public static class OutputDefinition {
        private String name;
        private String type;
        private String description;
    }
}
