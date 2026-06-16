package com.llmops.workflow.agent.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Agent思考过程DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AgentThoughtDTO {

    private Integer step; // 思考步骤序号
    private String thought; // 思考内容
    private String action; // 行动类型（tool_call, answer, plan）
    private String actionInput; // 行动输入
    private ToolCall toolCall; // 工具调用
    private String observation; // 观察结果
    private Boolean isFinal; // 是否为最终答案
    private Long latencyMs; // 耗时

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ToolCall {
        private String toolName;
        private Map<String, Object> parameters;
        private String result;
        private Boolean success;
        private String error;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Thought {
        private Integer step;
        private String thought;
        private String action;
        private String actionInput;
        private String observation;
        private Long latencyMs;
    }
}
