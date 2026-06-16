package com.llmops.workflow.engine;

import com.llmops.workflow.dto.WorkflowNode;

/**
 * 节点执行器接口
 */
public interface NodeExecutor {

    /**
     * 获取节点类型
     */
    String getNodeType();

    /**
     * 执行节点
     *
     * @param node    节点定义
     * @param context 执行上下文
     * @return 执行结果
     */
    NodeExecutionResult execute(WorkflowNode node, ExecutionContext context);
}
