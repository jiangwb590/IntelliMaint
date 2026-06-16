package com.llmops.workflow.graph;

import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.action.AsyncNodeAction;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.exception.GraphStateException;
import com.llmops.workflow.dto.WorkflowDefinition;
import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.engine.ExecutionContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Graph 工作流执行引擎
 * 基于 Spring AI Alibaba Graph Runtime 实现
 */
@Slf4j
@Component
public class GraphWorkflowEngine {

    private final Map<String, CompiledGraph> compiledGraphCache = new ConcurrentHashMap<>();

    public CompiledGraph compileWorkflow(WorkflowDefinition definition) throws GraphStateException {
        String workflowId = String.valueOf(definition.hashCode());
        if (compiledGraphCache.containsKey(workflowId)) {
            return compiledGraphCache.get(workflowId);
        }

        log.info("[GraphEngine] 编译工作流: nodeCount={}",
                definition.getNodes() != null ? definition.getNodes().size() : 0);

        StateGraph stateGraph = new StateGraph();

        if (definition.getNodes() != null) {
            for (WorkflowNode node : definition.getNodes()) {
                registerNode(stateGraph, node);
            }
        }

        if (definition.getEdges() != null) {
            for (var edge : definition.getEdges()) {
                String sourceId = edge.getSource();
                String targetId = edge.getTarget();
                log.debug("[GraphEngine] 添加边: {} -> {}", sourceId, targetId);
                stateGraph.addEdge(sourceId, targetId);
            }
        }

        CompiledGraph compiledGraph = stateGraph.compile();
        compiledGraphCache.put(workflowId, compiledGraph);
        return compiledGraph;
    }

    private void registerNode(StateGraph stateGraph, WorkflowNode node) throws GraphStateException {
        String nodeId = node.getId();
        String nodeType = node.getType();

        NodeAction nodeAction = state -> {
            log.debug("[GraphEngine] 执行节点: nodeId={}, nodeType={}", nodeId, nodeType);
            Map<String, Object> result = new HashMap<>(state.data() != null ? state.data() : new HashMap<>());
            result.put("currentNodeId", nodeId);
            result.put("currentNodeType", nodeType);
            result.put("nodeData", node.getData());
            return result;
        };

        AsyncNodeAction asyncAction = AsyncNodeAction.node_async(nodeAction);
        stateGraph.addNode(nodeId, asyncAction);

        // 如果是开始节点，添加从 START 到该节点的边
        if ("start".equals(nodeType)) {
            stateGraph.addEdge(StateGraph.START, nodeId);
        }
    }

    public Map<String, Object> execute(CompiledGraph compiledGraph, ExecutionContext context) {
        RunnableConfig config = RunnableConfig.builder()
                .threadId(context.getExecutionId().toString())
                .build();

        Map<String, Object> inputs = new HashMap<>();
        inputs.put("inputs", context.getInputs());
        inputs.put("executionId", context.getExecutionId().toString());

        try {
            OverAllState result = compiledGraph.invoke(inputs, config).orElseThrow();
            return result.data();
        } catch (Exception e) {
            log.error("[GraphEngine] 执行失败", e);
            throw new RuntimeException("工作流执行失败: " + e.getMessage(), e);
        }
    }

    public Flux<Map<String, Object>> streamExecute(CompiledGraph compiledGraph, ExecutionContext context) {
        try {
            RunnableConfig config = RunnableConfig.builder()
                    .threadId(context.getExecutionId().toString())
                    .build();

            Map<String, Object> inputs = new HashMap<>();
            inputs.put("inputs", context.getInputs());
            inputs.put("executionId", context.getExecutionId().toString());

            return compiledGraph.stream(inputs, config)
                    .map(nodeOutput -> nodeOutput.state().data());
        } catch (Exception e) {
            log.error("[GraphEngine] 流式执行失败", e);
            return Flux.error(e);
        }
    }

    public void clearCache() {
        compiledGraphCache.clear();
    }
}
