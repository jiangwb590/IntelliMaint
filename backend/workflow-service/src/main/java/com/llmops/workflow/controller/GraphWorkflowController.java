package com.llmops.workflow.controller;

import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.GraphRepresentation;
import com.llmops.common.result.Result;
import com.llmops.workflow.dto.WorkflowDefinition;
import com.llmops.workflow.graph.GraphWorkflowEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Graph 工作流控制器
 * 提供基于 Graph Runtime 的工作流编排接口
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/graph-workflows")
@RequiredArgsConstructor
public class GraphWorkflowController {

    private final GraphWorkflowEngine graphWorkflowEngine;

    /**
     * 编译工作流为 Graph
     */
    @PostMapping("/compile")
    public Result<Map<String, Object>> compileWorkflow(@RequestBody WorkflowDefinition definition) {
        try {
            CompiledGraph graph = graphWorkflowEngine.compileWorkflow(definition);
            Map<String, Object> result = new HashMap<>();
            result.put("compiled", true);
            result.put("nodeCount", definition.getNodes() != null ? definition.getNodes().size() : 0);
            return Result.success(result);
        } catch (Exception e) {
            log.error("编译工作流失败", e);
            return Result.error("编译失败: " + e.getMessage());
        }
    }

    /**
     * 获取工作流的 Mermaid 图表示
     */
    @PostMapping("/mermaid")
    public Result<String> getMermaidDiagram(@RequestBody WorkflowDefinition definition) {
        try {
            CompiledGraph graph = graphWorkflowEngine.compileWorkflow(definition);
            GraphRepresentation representation = graph.getGraph(GraphRepresentation.Type.MERMAID);
            String mermaid = representation != null ? representation.toString() : "";
            return Result.success(mermaid);
        } catch (Exception e) {
            log.error("获取图表示失败", e);
            return Result.error("获取失败: " + e.getMessage());
        }
    }

    /**
     * 清除编译缓存
     */
    @DeleteMapping("/cache")
    public Result<Void> clearCache() {
        graphWorkflowEngine.clearCache();
        return Result.success();
    }
}
