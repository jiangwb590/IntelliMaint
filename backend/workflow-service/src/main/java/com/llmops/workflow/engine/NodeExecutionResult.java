package com.llmops.workflow.engine;

import lombok.Builder;
import lombok.Data;

import java.util.Map;

/**
 * 节点执行结果
 */
@Data
@Builder
public class NodeExecutionResult {

    /**
     * 是否成功
     */
    private boolean success;

    /**
     * 执行状态
     * - completed: 完成执行
     * - waiting_approval: 等待人工审批
     * - waiting_input: 等待用户输入
     * - skipped: 跳过执行
     */
    private String status;

    /**
     * 输出数据
     */
    private Map<String, Object> outputs;

    /**
     * 错误信息
     */
    private String errorMessage;

    /**
     * 选中的分支ID（用于条件分支节点）
     */
    private String selectedBranchId;

    /**
     * 是否需要暂停工作流
     */
    public boolean needsPause() {
        return "waiting_approval".equals(status) || "waiting_input".equals(status);
    }
}
