package com.llmops.workflow.graph;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.engine.ExecutionContext;
import com.llmops.workflow.engine.NodeExecutionResult;
import com.llmops.workflow.engine.NodeExecutor;
import com.llmops.workflow.engine.NodeExecutorFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Graph 节点执行器
 * 适配现有 NodeExecutor 到 Graph Runtime
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GraphNodeExecutor {

    private final NodeExecutorFactory nodeExecutorFactory;

    public Map<String, Object> execute(WorkflowNode node,
                                        OverAllState state,
                                        ExecutionContext context) {
        String nodeId = node.getId();
        String nodeType = node.getType();

        log.info("[GraphNodeExecutor] 执行节点: nodeId={}, nodeType={}", nodeId, nodeType);

        Map<String, Object> stateData = new HashMap<>(state.data() != null ? state.data() : new HashMap<>());

        try {
            syncStateToContext(stateData, context);

            NodeExecutor executor = nodeExecutorFactory.getExecutor(nodeType);
            NodeExecutionResult result = executor.execute(node, context);

            syncResultToState(result, stateData, nodeId);

            context.recordNodeExecution(nodeId,
                    result.isSuccess() ? "completed" : "failed",
                    result.getErrorMessage());

            log.info("[GraphNodeExecutor] 节点执行完成: nodeId={}, success={}", nodeId, result.isSuccess());

        } catch (Exception e) {
            log.error("[GraphNodeExecutor] 节点执行失败: nodeId={}", nodeId, e);
            context.recordNodeExecution(nodeId, "failed", e.getMessage());
            stateData.put("error", e.getMessage());
            stateData.put("errorNodeId", nodeId);
        }

        return stateData;
    }

    @SuppressWarnings("unchecked")
    private void syncStateToContext(Map<String, Object> stateData, ExecutionContext context) {
        if (stateData.containsKey("variables")) {
            Object varsObj = stateData.get("variables");
            if (varsObj instanceof Map) {
                Map<String, Object> vars = (Map<String, Object>) varsObj;
                vars.forEach(context::setVariable);
            }
        }

        if (stateData.containsKey("outputs")) {
            Object outputsObj = stateData.get("outputs");
            if (outputsObj instanceof Map) {
                Map<String, Object> outputs = (Map<String, Object>) outputsObj;
                outputs.forEach((nodeId, outputObj) -> {
                    if (outputObj instanceof Map) {
                        context.setNodeOutput(nodeId, (Map<String, Object>) outputObj);
                    }
                });
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void syncResultToState(NodeExecutionResult result,
                                    Map<String, Object> stateData,
                                    String nodeId) {
        if (result.getOutputs() != null) {
            Map<String, Object> outputs;
            Object outputsObj = stateData.get("outputs");
            if (outputsObj instanceof Map) {
                outputs = (Map<String, Object>) outputsObj;
            } else {
                outputs = new HashMap<>();
                stateData.put("outputs", outputs);
            }
            // 将节点输出作为 Object 存储（Map<String, Object> 本身也是 Object）
            outputs.put(nodeId, (Object) result.getOutputs());
        }

        stateData.put("lastNodeId", nodeId);
        stateData.put("lastNodeSuccess", result.isSuccess());
    }
}
