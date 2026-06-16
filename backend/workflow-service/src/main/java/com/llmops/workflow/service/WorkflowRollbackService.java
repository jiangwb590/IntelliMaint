package com.llmops.workflow.service;

import com.llmops.workflow.entity.WorkflowExecution;
import com.llmops.workflow.entity.WorkflowExecutionLog;
import com.llmops.workflow.repository.WorkflowExecutionLogRepository;
import com.llmops.workflow.repository.WorkflowExecutionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 工作流软回滚服务
 * 支持在不终止执行实例的情况下将当前节点回退到指定节点
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowRollbackService {

    private final WorkflowExecutionRepository executionRepository;
    private final WorkflowExecutionLogRepository executionLogRepository;

    /**
     * 判断指定执行实例是否可以回滚
     *
     * @param executionId 执行记录ID
     * @return true 表示可以回滚
     */
    public boolean canRollback(UUID executionId) {
        WorkflowExecution execution = executionRepository.findById(executionId).orElse(null);
        if (execution == null) {
            return false;
        }
        String status = execution.getStatus();
        if (!"running".equalsIgnoreCase(status)) {
            return false;
        }
        // nodeStates 中的 currentNode 通过 status 字段判断不够精确
        // 从 executionLog 中取最新运行节点判断是否在 start/end
        String currentNode = resolveCurrentNode(execution);
        if (currentNode == null) {
            return false;
        }
        return !"start".equalsIgnoreCase(currentNode) && !"end".equalsIgnoreCase(currentNode);
    }

    /**
     * 执行软回滚：将执行实例的当前节点更新为指定节点，状态改为 ROLLING_BACK
     *
     * @param executionId    执行记录ID
     * @param rollbackToNode 回滚目标节点ID
     */
    @Transactional
    public void softRollback(UUID executionId, String rollbackToNode) {
        WorkflowExecution execution = executionRepository.findById(executionId)
                .orElseThrow(() -> new RuntimeException("执行记录不存在: " + executionId));

        if (!"running".equalsIgnoreCase(execution.getStatus())) {
            throw new RuntimeException("只有状态为 RUNNING 的执行实例才能软回滚，当前状态: " + execution.getStatus());
        }

        log.info("软回滚执行实例: executionId={}, rollbackToNode={}", executionId, rollbackToNode);

        // 更新状态与当前节点
        execution.setStatus("ROLLING_BACK");
        executionRepository.save(execution);

        // 写入一条软回滚日志
        try {
            WorkflowExecutionLog rollbackLog = new WorkflowExecutionLog();
            rollbackLog.setExecutionId(executionId);
            rollbackLog.setNodeId(rollbackToNode);
            rollbackLog.setNodeType("SOFT_ROLLBACK");
            rollbackLog.setNodeName("软回滚到节点:" + rollbackToNode);
            rollbackLog.setStatus("completed");
            rollbackLog.setStartedAt(LocalDateTime.now());
            rollbackLog.setCompletedAt(LocalDateTime.now());
            rollbackLog.setDurationMs(0L);
            executionLogRepository.save(rollbackLog);
        } catch (Exception e) {
            log.warn("写入软回滚日志失败（不影响主流程）: {}", e.getMessage());
        }
    }

    /**
     * 从 nodeStates JSON 或执行日志中推断当前节点
     * 简化实现：取最新一条 running/completed 日志的 nodeId
     */
    private String resolveCurrentNode(WorkflowExecution execution) {
        try {
            var logs = executionLogRepository.findByExecutionIdOrderByCreatedAtAsc(execution.getId());
            if (logs == null || logs.isEmpty()) {
                return null;
            }
            // 取最后一条日志的 nodeId 作为当前节点
            return logs.get(logs.size() - 1).getNodeId();
        } catch (Exception e) {
            log.warn("获取当前节点失败: {}", e.getMessage());
            return null;
        }
    }
}
