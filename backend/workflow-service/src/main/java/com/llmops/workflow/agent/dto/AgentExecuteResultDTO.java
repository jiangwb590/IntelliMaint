package com.llmops.workflow.agent.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Agent执行结果DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AgentExecuteResultDTO {

    private Boolean success;
    private String finalAnswer; // 最终答案
    private List<AgentThoughtDTO> thoughts; // 完整思考过程
    private Integer totalSteps; // 总步骤数
    private Long totalTokens; // 总Token消耗
    private Long totalLatencyMs; // 总耗时
    private Map<String, Object> metadata; // 元数据

    // 使用的工具统计
    private List<ToolUsage> toolUsages;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ToolUsage {
        private String toolName;
        private Integer callCount;
        private Long totalLatencyMs;
    }
}
