package com.llmops.workflow.agent.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * Agent执行请求DTO
 */
@Data
public class AgentExecuteRequestDTO {

    private String query; // 用户查询/任务目标
    private String modelName; // 使用的模型
    private List<String> availableTools; // 可用工具列表
    private List<String> knowledgeBaseIds; // 关联的知识库
    private Integer maxIterations; // 最大迭代次数（默认10）
    private Boolean useMemory; // 是否使用记忆
    private Map<String, Object> context; // 额外上下文

    public Integer getMaxIterations() {
        return maxIterations != null ? maxIterations : 10;
    }

    public Boolean getUseMemory() {
        return useMemory != null ? useMemory : true;
    }
}
