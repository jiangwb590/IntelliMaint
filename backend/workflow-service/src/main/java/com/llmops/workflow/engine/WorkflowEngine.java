package com.llmops.workflow.engine;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.workflow.dto.WorkflowDefinition;
import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.entity.Workflow;
import com.llmops.workflow.entity.WorkflowExecution;
import com.llmops.workflow.entity.WorkflowExecutionLog;
import com.llmops.workflow.repository.WorkflowExecutionLogRepository;
import com.llmops.workflow.repository.WorkflowExecutionRepository;
import com.llmops.workflow.repository.WorkflowRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工作流执行引擎
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkflowEngine {

    private final WorkflowRepository workflowRepository;
    private final WorkflowExecutionRepository executionRepository;
    private final WorkflowExecutionLogRepository executionLogRepository;
    private final ObjectMapper objectMapper;
    private final NodeExecutorFactory nodeExecutorFactory;

    // 存储正在执行的工作流
    private final Map<UUID, ExecutionContext> runningExecutions = new ConcurrentHashMap<>();

    /**
     * 执行工作流
     */
    public WorkflowExecution execute(UUID workflowId, Map<String, Object> inputs, UUID triggeredBy) {
        Workflow workflow = workflowRepository.findById(workflowId)
                .orElseThrow(() -> new RuntimeException("工作流不存在"));

        // 允许草稿状态的工作流进行测试执行
        if (!"published".equals(workflow.getStatus()) && !"draft".equals(workflow.getStatus())) {
            throw new RuntimeException("工作流状态异常，无法执行");
        }

        // 解析工作流定义
        WorkflowDefinition definition;
        try {
            definition = objectMapper.readValue(workflow.getDefinition(), WorkflowDefinition.class);
        } catch (Exception e) {
            throw new RuntimeException("解析工作流定义失败", e);
        }

        // 创建执行记录
        WorkflowExecution execution = new WorkflowExecution();
        execution.setWorkflowId(workflowId);
        execution.setStatus("running");
        execution.setStartedAt(LocalDateTime.now());
        execution.setTriggeredBy(triggeredBy);
        execution.setTriggerType("manual");
        
        try {
            execution.setInputs(objectMapper.writeValueAsString(inputs));
        } catch (Exception e) {
            log.error("序列化输入参数失败", e);
        }
        
        execution = executionRepository.save(execution);

        // 同步执行工作流（为了调试，改为同步执行）
        try {
            runWorkflow(execution.getId(), definition, inputs);
        } catch (Exception e) {
            log.error("工作流执行异常: executionId={}", execution.getId(), e);
            execution.setStatus("failed");
            execution.setErrorMessage(e.getMessage());
            executionRepository.save(execution);
        }

        // 重新加载执行记录以获取最新状态
        execution = executionRepository.findById(execution.getId()).orElse(execution);

        return execution;
    }

    /**
     * 运行工作流
     */
    private void runWorkflow(UUID executionId, WorkflowDefinition definition, Map<String, Object> inputs) {
        log.info("开始执行工作流: executionId={}", executionId);
        ExecutionContext context = new ExecutionContext(executionId, inputs);
        runningExecutions.put(executionId, context);

        try {
            // 获取开始节点
            WorkflowNode startNode = findStartNode(definition);
            if (startNode == null) {
                throw new RuntimeException("工作流没有开始节点");
            }

            log.info("找到开始节点: nodeId={}", startNode.getId());

            // 从开始节点执行
            executeNode(startNode, definition, context);

            // 检查是否暂停（人工审批场景）
            if (context.isPaused()) {
                log.info("工作流已暂停，等待人工审批: executionId={}", executionId);
                return;
            }

            log.info("工作流执行完成: executionId={}", executionId);

            // 执行完成
            completeExecution(executionId, context, null);

        } catch (Exception e) {
            log.error("工作流执行失败: executionId={}", executionId, e);
            completeExecution(executionId, context, e.getMessage());
        } finally {
            runningExecutions.remove(executionId);
        }
    }

    /**
     * 执行单个节点
     */
    private void executeNode(WorkflowNode node, WorkflowDefinition definition, ExecutionContext context) {
        log.info("执行节点: executionId={}, nodeId={}, nodeType={}", 
                context.getExecutionId(), node.getId(), node.getType());

        // 创建执行日志
        WorkflowExecutionLog execLog = new WorkflowExecutionLog();
        execLog.setExecutionId(context.getExecutionId());
        execLog.setNodeId(node.getId());
        execLog.setNodeType(node.getType());
        execLog.setNodeName(node.getName());
        execLog.setStatus("running");
        execLog.setStartedAt(LocalDateTime.now());
        
        // 尝试获取节点输入
        try {
            Map<String, Object> nodeInputs = new HashMap<>();
            nodeInputs.put("inputs", context.getInputs());
            execLog.setInputs(nodeInputs);
        } catch (Exception e) {
            log.warn("记录节点输入失败: {}", e.getMessage());
        }
        
        execLog = executionLogRepository.save(execLog);

        try {
            // 获取节点执行器
            NodeExecutor executor = nodeExecutorFactory.getExecutor(node.getType());
            
            // 执行节点
            NodeExecutionResult result = executor.execute(node, context);
            
            // 检查是否需要暂停（人工审批场景）
            if (result.needsPause()) {
                log.info("节点需要暂停，等待人工审批: nodeId={}, status={}", node.getId(), result.getStatus());
                updateExecutionLog(execLog, result.getStatus(), result.getErrorMessage(), result.getOutputs());
                pauseExecution(context.getExecutionId(), context, node.getId(), result.getOutputs());
                return;
            }
            
            if (!result.isSuccess()) {
                // 节点执行失败，但未抛出异常
                updateExecutionLog(execLog, "failed", result.getErrorMessage(), null);
                handleNodeFailure(node, definition, context, result.getErrorMessage(), null);
                return;
            }
            
            // 保存节点执行结果到上下文
            context.setNodeOutput(node.getId(), result.getOutputs());

            // 更新执行日志
            updateExecutionLog(execLog, "completed", null, result.getOutputs());

            // 记录节点执行状态
            context.recordNodeExecution(node.getId(), "completed", null);

            // 特殊处理：结束节点 - 设置最终输出
            if ("end".equals(node.getType())) {
                log.info("结束节点执行完成，设置最终输出: {}", result.getOutputs());
                context.setFinalOutputs(result.getOutputs());
                return;
            }

            // 特殊处理：循环节点
            if ("loop".equals(node.getType())) {
                executeLoopNode(node, definition, context, result);
                return;
            }

            // 查找下一个节点
            List<WorkflowNode> nextNodes = findNextNodes(node, definition, context);
            
            // 执行下一个节点
            for (WorkflowNode nextNode : nextNodes) {
                executeNode(nextNode, definition, context);
            }

        } catch (Exception e) {
            log.error("节点执行失败: executionId={}, nodeId={}", 
                    context.getExecutionId(), node.getId(), e);
            
            // 更新执行日志为失败
            Map<String, Object> errorInfo = new HashMap<>();
            errorInfo.put("errorType", e.getClass().getSimpleName());
            errorInfo.put("errorMessage", e.getMessage());
            updateExecutionLog(execLog, "failed", e.getMessage(), null);
            execLog.setErrorInfo(errorInfo);
            executionLogRepository.save(execLog);
            
            context.recordNodeExecution(node.getId(), "failed", e.getMessage());
            
            // 查找并执行错误处理节点
            boolean handled = handleNodeFailure(node, definition, context, e.getMessage(), e.getClass().getSimpleName());
            
            if (!handled) {
                // 没有错误处理节点，继续抛出异常
                throw new RuntimeException("节点执行失败: " + node.getId(), e);
            }
        }
    }
    
    /**
     * 更新执行日志
     */
    private void updateExecutionLog(WorkflowExecutionLog execLog, String status, String errorMessage, Map<String, Object> outputs) {
        execLog.setStatus(status);
        execLog.setCompletedAt(LocalDateTime.now());
        if (execLog.getStartedAt() != null && execLog.getCompletedAt() != null) {
            execLog.setDurationMs(
                java.time.Duration.between(execLog.getStartedAt(), execLog.getCompletedAt()).toMillis()
            );
        }
        if (errorMessage != null) {
            Map<String, Object> errorInfo = new HashMap<>();
            errorInfo.put("message", errorMessage);
            execLog.setErrorInfo(errorInfo);
        }
        if (outputs != null) {
            execLog.setOutputs(outputs);
        }
        executionLogRepository.save(execLog);
    }
    
    /**
     * 处理节点执行失败
     * @return 是否有错误处理节点处理了错误
     */
    private boolean handleNodeFailure(WorkflowNode failedNode, WorkflowDefinition definition, 
                                       ExecutionContext context, String errorMessage, String errorType) {
        log.info("处理节点失败: nodeId={}, error={}", failedNode.getId(), errorMessage);
        
        // 设置错误信息到上下文
        context.setVariable("errorMessage", errorMessage);
        context.setVariable("errorNode", failedNode.getId());
        context.setVariable("errorType", errorType != null ? errorType : "ExecutionError");
        
        // 查找错误处理节点
        WorkflowNode errorNode = findErrorNodeForNode(failedNode, definition);
        
        if (errorNode != null) {
            log.info("找到错误处理节点: nodeId={}", errorNode.getId());
            context.recordNodeExecution(failedNode.getId(), "failed", errorMessage);
            
            try {
                NodeExecutor errorExecutor = nodeExecutorFactory.getExecutor(errorNode.getType());
                NodeExecutionResult result = errorExecutor.execute(errorNode, context);
                
                if (result.isSuccess()) {
                    context.setNodeOutput(errorNode.getId(), result.getOutputs());
                    context.recordNodeExecution(errorNode.getId(), "completed", null);
                    
                    // 检查是否需要重试
                    if ("retry".equals(result.getOutputs().get("result"))) {
                        String retryNode = (String) result.getOutputs().get("retryNode");
                        if (retryNode != null) {
                            WorkflowNode nodeToRetry = findNodeById(retryNode, definition);
                            if (nodeToRetry != null) {
                                log.info("重试节点: nodeId={}", retryNode);
                                executeNode(nodeToRetry, definition, context);
                            }
                        }
                    }
                    
                    return true;
                }
            } catch (Exception e) {
                log.error("错误处理节点执行失败: nodeId={}", errorNode.getId(), e);
            }
        }
        
        return false;
    }
    
    /**
     * 执行循环节点
     */
    private void executeLoopNode(WorkflowNode loopNode, WorkflowDefinition definition, 
                                  ExecutionContext context, NodeExecutionResult loopResult) {
        log.info("执行循环节点: nodeId={}", loopNode.getId());
        
        // 获取循环次数
        Integer totalIterations = (Integer) loopResult.getOutputs().get("totalIterations");
        if (totalIterations == null || totalIterations <= 0) {
            log.info("循环次数为0，跳过循环体");
            // 继续执行循环节点之后的节点
            List<WorkflowNode> nextNodes = findNextNodes(loopNode, definition, context);
            for (WorkflowNode nextNode : nextNodes) {
                executeNode(nextNode, definition, context);
            }
            return;
        }
        
        // 查找循环体内的节点（通过特殊的边标记 "loopBody"）
        List<WorkflowNode> loopBodyNodes = findLoopBodyNodes(loopNode, definition);
        
        if (loopBodyNodes.isEmpty()) {
            log.info("循环节点没有循环体，继续执行后续节点");
            // 继续执行循环节点之后的节点
            List<WorkflowNode> nextNodes = findNextNodes(loopNode, definition, context);
            for (WorkflowNode nextNode : nextNodes) {
                executeNode(nextNode, definition, context);
            }
            return;
        }
        
        log.info("循环体包含 {} 个节点", loopBodyNodes.size());
        
        // 执行循环体
        for (int i = 0; i < totalIterations; i++) {
            log.info("执行循环迭代: {}/{}", i + 1, totalIterations);
            
            // 设置循环变量
            context.setVariable("loopIndex", i);
            context.setVariable("loopCount", totalIterations);
            context.setVariable("loopFirst", i == 0);
            context.setVariable("loopLast", i == totalIterations - 1);
            
            // 执行循环体内的每个节点
            for (WorkflowNode bodyNode : loopBodyNodes) {
                try {
                    executeLoopBodyNode(bodyNode, definition, context, loopNode.getId());
                } catch (Exception e) {
                    log.error("循环体节点执行失败: iteration={}, nodeId={}", i, bodyNode.getId(), e);
                    // 循环体执行失败，检查是否有错误处理
                    boolean handled = handleNodeFailure(bodyNode, definition, context, e.getMessage(), e.getClass().getSimpleName());
                    if (!handled) {
                        throw new RuntimeException("循环体执行失败", e);
                    }
                }
            }
        }
        
        log.info("循环执行完成");
        
        // 继续执行循环节点之后的节点
        List<WorkflowNode> nextNodes = findNextNodes(loopNode, definition, context);
        for (WorkflowNode nextNode : nextNodes) {
            executeNode(nextNode, definition, context);
        }
    }
    
    /**
     * 查找循环体内的节点
     */
    private List<WorkflowNode> findLoopBodyNodes(WorkflowNode loopNode, WorkflowDefinition definition) {
        List<WorkflowNode> bodyNodes = new ArrayList<>();
        
        if (definition.getEdges() == null) {
            return bodyNodes;
        }
        
        // 查找从循环节点出发、带有 loopBody 标记的边
        for (var edge : definition.getEdges()) {
            if (loopNode.getId().equals(edge.getSource())) {
                // 检查是否是循环体边
                if ("loopBody".equals(edge.getSourceHandle()) || 
                    (edge.getId() != null && edge.getId().contains("loopBody"))) {
                    WorkflowNode targetNode = findNodeById(edge.getTarget(), definition);
                    if (targetNode != null) {
                        bodyNodes.add(targetNode);
                    }
                }
            }
        }
        
        return bodyNodes;
    }
    
    /**
     * 执行循环体内的节点
     */
    private void executeLoopBodyNode(WorkflowNode node, WorkflowDefinition definition, 
                                      ExecutionContext context, String loopNodeId) {
        log.info("执行循环体节点: nodeId={}, type={}", node.getId(), node.getType());
        
        // 跳过循环节点本身，避免无限循环
        if ("loop".equals(node.getType())) {
            log.warn("循环体内不能包含循环节点，跳过");
            return;
        }
        
        try {
            NodeExecutor executor = nodeExecutorFactory.getExecutor(node.getType());
            NodeExecutionResult result = executor.execute(node, context);
            
            if (result.isSuccess()) {
                context.setNodeOutput(node.getId(), result.getOutputs());
                context.recordNodeExecution(node.getId(), "completed", null);
                
                // 查找并执行循环体内的下一个节点
                List<WorkflowNode> nextNodes = findNextNodesInLoopBody(node, definition, loopNodeId);
                for (WorkflowNode nextNode : nextNodes) {
                    executeLoopBodyNode(nextNode, definition, context, loopNodeId);
                }
            } else {
                context.recordNodeExecution(node.getId(), "failed", result.getErrorMessage());
                throw new RuntimeException(result.getErrorMessage());
            }
        } catch (Exception e) {
            log.error("循环体节点执行失败: nodeId={}", node.getId(), e);
            throw e;
        }
    }
    
    /**
     * 查找循环体内的下一个节点
     */
    private List<WorkflowNode> findNextNodesInLoopBody(WorkflowNode currentNode, WorkflowDefinition definition, String loopNodeId) {
        List<WorkflowNode> nextNodes = new ArrayList<>();
        
        if (definition.getEdges() == null) {
            return nextNodes;
        }
        
        for (var edge : definition.getEdges()) {
            if (currentNode.getId().equals(edge.getSource())) {
                // 排除指向循环节点外部的边
                if (!edge.getTarget().equals(loopNodeId) && !edge.getTarget().startsWith("end_")) {
                    WorkflowNode targetNode = findNodeById(edge.getTarget(), definition);
                    if (targetNode != null) {
                        nextNodes.add(targetNode);
                    }
                }
            }
        }
        
        return nextNodes;
    }
    
    /**
     * 查找节点对应的错误处理节点
     */
    private WorkflowNode findErrorNodeForNode(WorkflowNode node, WorkflowDefinition definition) {
        if (definition.getEdges() == null) {
            return null;
        }
        
        // 查找从该节点连接到错误处理节点的边
        for (var edge : definition.getEdges()) {
            if (node.getId().equals(edge.getSource())) {
                // 检查目标节点是否是错误处理节点
                WorkflowNode targetNode = findNodeById(edge.getTarget(), definition);
                if (targetNode != null && "error".equals(targetNode.getType())) {
                    return targetNode;
                }
            }
        }
        
        return null;
    }
    
    /**
     * 根据ID查找节点
     */
    private WorkflowNode findNodeById(String nodeId, WorkflowDefinition definition) {
        if (definition.getNodes() == null) {
            return null;
        }
        return definition.getNodes().stream()
                .filter(n -> nodeId.equals(n.getId()))
                .findFirst()
                .orElse(null);
    }

    /**
     * 查找开始节点
     */
    private WorkflowNode findStartNode(WorkflowDefinition definition) {
        if (definition.getNodes() == null) {
            return null;
        }
        return definition.getNodes().stream()
                .filter(node -> "start".equals(node.getType()))
                .findFirst()
                .orElse(null);
    }

/**
     * 查找下一个节点
     */
    private List<WorkflowNode> findNextNodes(WorkflowNode currentNode, 
                                             WorkflowDefinition definition, 
                                             ExecutionContext context) {
        List<WorkflowNode> nextNodes = new ArrayList<>();
        
        if (definition.getEdges() == null) {
            return nextNodes;
        }

        log.info("查找下一个节点: currentNodeId={}, edgeCount={}", 
                currentNode.getId(), definition.getEdges().size());

        // 特殊处理：条件分支节点
        if ("condition".equals(currentNode.getType())) {
            String selectedBranchId = (String) context.getVariable("selectedBranchId");
            log.info("条件分支节点: currentNodeId={}, selectedBranchId={}", 
                    currentNode.getId(), selectedBranchId);

            if (selectedBranchId == null) {
                log.warn("条件分支节点没有选中的分支ID，使用默认分支");
                return nextNodes;
            }

            // 从 selectedBranchId 中提取分支索引（最后一个下划线后的数字）
            int selectedBranchIndex = -1;
            if (selectedBranchId != null && selectedBranchId.contains("_")) {
                String[] parts = selectedBranchId.split("_");
                try {
                    selectedBranchIndex = Integer.parseInt(parts[parts.length - 1]);
                } catch (NumberFormatException e) {
                    log.warn("无法从 selectedBranchId 提取索引: {}", selectedBranchId);
                }
            }
            log.info("选中分支的索引: {}", selectedBranchIndex);

            // 打印所有相关边
            for (var edge : definition.getEdges()) {
                if (currentNode.getId().equals(edge.getSource())) {
                    log.info("检查边: edgeId={}, sourceHandle={}, target={}", 
                            edge.getId(), edge.getSourceHandle(), edge.getTarget());
                }
            }

            // 查找匹配的边
            for (var edge : definition.getEdges()) {
                if (currentNode.getId().equals(edge.getSource())) {
                    String sourceHandle = edge.getSourceHandle();
                    boolean matched = false;
                    
                    // 方法1：精确匹配 selectedBranchId
                    if (selectedBranchId.equals(sourceHandle)) {
                        log.info("精确匹配: sourceHandle={} equals selectedBranchId={}", 
                                sourceHandle, selectedBranchId);
                        matched = true;
                    }
                    
                    // 方法2：根据分支索引匹配
                    if (!matched && selectedBranchIndex >= 0 && sourceHandle != null) {
                        // 从 sourceHandle 中提取索引
                        if (sourceHandle.contains("_")) {
                            String[] parts = sourceHandle.split("_");
                            try {
                                int sourceHandleIndex = Integer.parseInt(parts[parts.length - 1]);
                                if (selectedBranchIndex == sourceHandleIndex) {
                                    log.info("索引匹配: sourceHandleIndex={} equals selectedBranchIndex={}", 
                                            sourceHandleIndex, selectedBranchIndex);
                                    matched = true;
                                }
                            } catch (NumberFormatException e) {
                                // 忽略
                            }
                        }
                    }
                    
                    // 方法3：从边ID中提取分支索引匹配
                    if (!matched && selectedBranchIndex >= 0) {
                        String edgeId = edge.getId();
                        if (edgeId != null && edgeId.contains("branch_")) {
                            // 从边ID中提取分支索引
                            int branchIdx = edgeId.indexOf("branch_");
                            String afterBranch = edgeId.substring(branchIdx + 7); // "branch_" 长度为 7
                            // 找到下一个 "-" 或结束
                            int dashIdx = afterBranch.indexOf('-');
                            String branchPart = dashIdx > 0 ? afterBranch.substring(0, dashIdx) : afterBranch;
                            // 提取最后一个数字作为索引
                            if (branchPart.contains("_")) {
                                String[] parts = branchPart.split("_");
                                try {
                                    int edgeBranchIndex = Integer.parseInt(parts[parts.length - 1]);
                                    if (selectedBranchIndex == edgeBranchIndex) {
                                        log.info("边ID索引匹配: edgeBranchIndex={} equals selectedBranchIndex={}", 
                                                edgeBranchIndex, selectedBranchIndex);
                                        matched = true;
                                    }
                                } catch (NumberFormatException e) {
                                    // 忽略
                                }
                            }
                        }
                    }

                    if (matched) {
                        log.info("找到匹配的边: edgeId={}, sourceHandle={}", 
                                edge.getId(), sourceHandle);

                        // 查找目标节点
                        definition.getNodes().stream()
                                .filter(node -> node.getId().equals(edge.getTarget()))
                                .findFirst()
                                .ifPresent(nextNodes::add);
                    } else {
                        log.debug("跳过不匹配的分支: sourceHandle={}, selectedBranchId={}", 
                                sourceHandle, selectedBranchId);
                    }
                }
            }

            log.info("条件分支节点找到的下一个节点数量: {}", nextNodes.size());
            return nextNodes;
        }

        // 特殊处理：人工审批节点 - 根据审批结果选择分支
        if ("humanApproval".equals(currentNode.getType())) {
            // 获取审批结果
            String approvalResult = (String) context.getVariable("approvalResult");
            Map<String, Object> nodeOutput = context.getNodeOutput(currentNode.getId());
            if (nodeOutput != null && nodeOutput.get("status") != null) {
                approvalResult = (String) nodeOutput.get("status");
            }
            log.info("人工审批节点: currentNodeId={}, approvalResult={}", 
                    currentNode.getId(), approvalResult);

            // 查找匹配的边
            for (var edge : definition.getEdges()) {
                if (currentNode.getId().equals(edge.getSource())) {
                    String condition = edge.getCondition();
                    log.info("检查边: edgeId={}, target={}, condition={}", 
                            edge.getId(), edge.getTarget(), condition);
                    
                    // 如果边没有条件，或者是默认边，则匹配
                    if (condition == null || condition.isEmpty()) {
                        // 检查 sourceHandle 是否匹配审批结果
                        String sourceHandle = edge.getSourceHandle();
                        if (sourceHandle != null && sourceHandle.contains("-")) {
                            // 格式如 "output-approved" 或 "output-rejected"
                            String handleResult = sourceHandle.substring(sourceHandle.lastIndexOf("-") + 1);
                            if (handleResult.equals(approvalResult)) {
                                log.info("边匹配审批结果: sourceHandle={}, approvalResult={}", 
                                        sourceHandle, approvalResult);
                                definition.getNodes().stream()
                                        .filter(node -> node.getId().equals(edge.getTarget()))
                                        .findFirst()
                                        .ifPresent(nextNodes::add);
                            }
                        } else {
                            // 没有特殊标记的边，默认添加
                            definition.getNodes().stream()
                                    .filter(node -> node.getId().equals(edge.getTarget()))
                                    .findFirst()
                                    .ifPresent(nextNodes::add);
                        }
                    } else if (condition.equals(approvalResult)) {
                        // condition 字段匹配审批结果
                        log.info("边条件匹配审批结果: condition={}, approvalResult={}", 
                                condition, approvalResult);
                        definition.getNodes().stream()
                                .filter(node -> node.getId().equals(edge.getTarget()))
                                .findFirst()
                                .ifPresent(nextNodes::add);
                    }
                }
            }
            
            log.info("人工审批节点找到的下一个节点数量: {}", nextNodes.size());
            return nextNodes;
        }

        // 普通节点处理
        // 先检查上下文中是否有该节点输出的 nextPath（用于 confidence_decision 等自定义决策节点）
        Map<String, Object> currentNodeOutput = context.getNodeOutput(currentNode.getId());
        String nextPath = currentNodeOutput != null ? (String) currentNodeOutput.get("nextPath") : null;

        for (var edge : definition.getEdges()) {
            if (!currentNode.getId().equals(edge.getSource())) continue;

            String condition   = edge.getCondition();
            String sourceHandle = edge.getSourceHandle();

            // 1. 如果边有 condition 字段，跳过（由 condition 类型节点专门处理）
            if (condition != null && !condition.isEmpty()) {
                log.debug("跳过有条件的边: edgeId={}, condition={}", edge.getId(), condition);
                continue;
            }

            // 2. 如果边有 sourceHandle，且当前节点有 nextPath 输出，则按 nextPath 匹配
            if (sourceHandle != null && !sourceHandle.isEmpty()) {
                if (nextPath != null) {
                    if (!nextPath.equals(sourceHandle)) {
                        log.debug("sourceHandle 不匹配 nextPath，跳过: sourceHandle={}, nextPath={}", sourceHandle, nextPath);
                        continue;
                    }
                    log.info("sourceHandle 匹配 nextPath: sourceHandle={}", sourceHandle);
                } else {
                    // 没有 nextPath 时，有 sourceHandle 的边不走（避免多路并发）
                    log.debug("节点无 nextPath 输出，跳过带 sourceHandle 的边: sourceHandle={}", sourceHandle);
                    continue;
                }
            }

            // 3. 查找目标节点
            definition.getNodes().stream()
                    .filter(node -> node.getId().equals(edge.getTarget()))
                    .findFirst()
                    .ifPresent(nextNodes::add);
        }

        return nextNodes;
    }

    /**
     * 评估条件
     */
    private boolean evaluateCondition(String condition, ExecutionContext context) {
        // 简化实现，实际应该使用表达式引擎如 Spring EL 或 AviatorScript
        return true;
    }

    /**
     * 完成执行
     */
    private void completeExecution(UUID executionId, ExecutionContext context, String errorMessage) {
        WorkflowExecution execution = executionRepository.findById(executionId)
                .orElse(null);
        
        if (execution == null) {
            return;
        }

        execution.setCompletedAt(LocalDateTime.now());
        execution.setDurationMs(context.getDuration());
        
        if (errorMessage != null) {
            execution.setStatus("failed");
            execution.setErrorMessage(errorMessage);
        } else {
            execution.setStatus("completed");
            try {
                execution.setOutputs(objectMapper.writeValueAsString(context.getOutputs()));
            } catch (Exception e) {
                log.error("序列化输出结果失败", e);
            }
        }

        // 保存节点状态
        try {
            execution.setNodeStates(objectMapper.writeValueAsString(context.getNodeStates()));
        } catch (Exception e) {
            log.error("序列化节点状态失败", e);
        }

        executionRepository.save(execution);
    }

    /**
     * 暂停执行（人工审批场景）
     */
    private void pauseExecution(UUID executionId, ExecutionContext context, String currentNodeId, Map<String, Object> outputs) {
        WorkflowExecution execution = executionRepository.findById(executionId).orElse(null);
        
        if (execution == null) {
            return;
        }

        // 设置暂停标志
        context.setPaused(true);
        
        execution.setStatus("waiting_approval");
        
        // 保存暂停位置和上下文快照
        try {
            Map<String, Object> snapshot = new HashMap<>();
            snapshot.put("pausedAtNodeId", currentNodeId);
            snapshot.put("inputs", context.getInputs());
            snapshot.put("outputs", context.getOutputs());
            snapshot.put("nodeOutputs", context.getAllNodeOutputs());
            snapshot.put("nodeStates", context.getNodeStates());
            snapshot.put("pauseOutputs", outputs);
            
            execution.setNodeStates(objectMapper.writeValueAsString(snapshot));
        } catch (Exception e) {
            log.error("保存执行快照失败", e);
        }
        
        executionRepository.save(execution);
        log.info("工作流暂停，等待人工审批: executionId={}", executionId);
    }

    /**
     * 恢复执行（人工审批后）
     */
    public WorkflowExecution resume(UUID executionId) {
        WorkflowExecution execution = executionRepository.findById(executionId)
                .orElseThrow(() -> new RuntimeException("执行记录不存在"));

        if (!"waiting_approval".equals(execution.getStatus())) {
            throw new RuntimeException("工作流不在等待审批状态，无法恢复");
        }

        // 获取工作流定义
        Workflow workflow = workflowRepository.findById(execution.getWorkflowId())
                .orElseThrow(() -> new RuntimeException("工作流不存在"));

        WorkflowDefinition definition;
        try {
            definition = objectMapper.readValue(workflow.getDefinition(), WorkflowDefinition.class);
        } catch (Exception e) {
            throw new RuntimeException("解析工作流定义失败", e);
        }

        // 恢复执行上下文
        ExecutionContext context = restoreContext(execution);

        // 更新执行状态
        execution.setStatus("running");
        executionRepository.save(execution);

        // 从暂停位置继续执行
        try {
            resumeFromPausedNode(execution, definition, context);
        } catch (Exception e) {
            log.error("工作流恢复执行异常: executionId={}", executionId, e);
            execution.setStatus("failed");
            execution.setErrorMessage(e.getMessage());
            executionRepository.save(execution);
        }

        return executionRepository.findById(executionId).orElse(execution);
    }

    /**
     * 恢复执行上下文
     */
    @SuppressWarnings("unchecked")
    private ExecutionContext restoreContext(WorkflowExecution execution) {
        Map<String, Object> inputs = new HashMap<>();
        
        // 解析原始输入
        if (execution.getInputs() != null) {
            try {
                inputs = objectMapper.readValue(execution.getInputs(), new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
            } catch (Exception e) {
                log.error("解析输入参数失败", e);
            }
        }

        ExecutionContext context = new ExecutionContext(execution.getId(), inputs);

        // 恢复上下文状态
        if (execution.getNodeStates() != null) {
            try {
                Map<String, Object> snapshot = objectMapper.readValue(execution.getNodeStates(), new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
                
                // 恢复输出
                if (snapshot.get("outputs") != null) {
                    context.getOutputs().putAll((Map<String, Object>) snapshot.get("outputs"));
                }
                
                // 恢复节点输出
                if (snapshot.get("nodeOutputs") != null) {
                    Map<String, Map<String, Object>> nodeOutputs = (Map<String, Map<String, Object>>) snapshot.get("nodeOutputs");
                    for (Map.Entry<String, Map<String, Object>> entry : nodeOutputs.entrySet()) {
                        context.setNodeOutput(entry.getKey(), entry.getValue());
                    }
                }
            } catch (Exception e) {
                log.error("恢复上下文状态失败", e);
            }
        }

        return context;
    }

    /**
     * 从暂停节点恢复执行
     */
    private void resumeFromPausedNode(WorkflowExecution execution, WorkflowDefinition definition, ExecutionContext context) {
        log.info("恢复工作流执行: executionId={}", execution.getId());

        // 获取暂停位置
        String pausedAtNodeId = null;
        if (execution.getNodeStates() != null) {
            try {
                Map<String, Object> snapshot = objectMapper.readValue(execution.getNodeStates(), new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
                pausedAtNodeId = (String) snapshot.get("pausedAtNodeId");
            } catch (Exception e) {
                log.error("获取暂停位置失败", e);
            }
        }

        if (pausedAtNodeId == null) {
            throw new RuntimeException("无法确定暂停位置");
        }

        // 获取暂停的节点
        WorkflowNode pausedNode = findNodeById(pausedAtNodeId, definition);
        if (pausedNode == null) {
            throw new RuntimeException("暂停节点不存在: " + pausedAtNodeId);
        }

        runningExecutions.put(execution.getId(), context);

        try {
            // 重新执行人工审批节点（这次应该会检测到已审批）
            NodeExecutor executor = nodeExecutorFactory.getExecutor(pausedNode.getType());
            NodeExecutionResult result = executor.execute(pausedNode, context);

            if (!result.isSuccess()) {
                // 审批未通过（可能被拒绝）
                String errorMessage = result.getErrorMessage();
                if (errorMessage == null || errorMessage.isEmpty()) {
                    errorMessage = "审批被拒绝";
                }
                completeExecution(execution.getId(), context, errorMessage);
                return;
            }

            // 保存节点执行结果
            context.setNodeOutput(pausedNode.getId(), result.getOutputs());
            context.recordNodeExecution(pausedNode.getId(), "completed", null);

            // 查找下一个节点并继续执行
            List<WorkflowNode> nextNodes = findNextNodes(pausedNode, definition, context);
            
            for (WorkflowNode nextNode : nextNodes) {
                executeNode(nextNode, definition, context);
            }

            // 执行完成
            completeExecution(execution.getId(), context, null);

        } catch (Exception e) {
            log.error("恢复执行失败: executionId={}", execution.getId(), e);
            completeExecution(execution.getId(), context, e.getMessage());
        } finally {
            runningExecutions.remove(execution.getId());
        }

        log.info("工作流恢复执行完成: executionId={}", execution.getId());
    }

    /**
     * 获取执行上下文
     */
    public ExecutionContext getExecutionContext(UUID executionId) {
        return runningExecutions.get(executionId);
    }

    /**
     * 停止执行
     */
    public void stopExecution(UUID executionId) {
        ExecutionContext context = runningExecutions.get(executionId);
        if (context != null) {
            context.setStopped(true);
        }
    }
}
