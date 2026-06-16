package com.llmops.integration.controller;

import com.llmops.common.result.Result;
import com.llmops.integration.dto.KnowledgeGraphDTO;
import com.llmops.integration.service.KnowledgeGraphService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/knowledge-graph")
@RequiredArgsConstructor
@Tag(name = "知识图谱", description = "实体关系知识图谱API")
public class KnowledgeGraphController {

    private final KnowledgeGraphService knowledgeGraphService;

    @GetMapping
    @Operation(summary = "获取知识图谱数据")
    public Result<KnowledgeGraphDTO.GraphData> getGraph(
            @RequestHeader("X-Workspace-Id") String workspaceId) {
        return Result.success(knowledgeGraphService.getGraph(UUID.fromString(workspaceId)));
    }

    @PostMapping("/nodes")
    @Operation(summary = "创建图谱节点")
    public Result<KnowledgeGraphDTO.GraphNode> createNode(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestBody KnowledgeGraphDTO.CreateNodeRequest request) {
        return Result.success(knowledgeGraphService.createNode(UUID.fromString(workspaceId), request));
    }

    @PostMapping("/edges")
    @Operation(summary = "创建图谱关系")
    public Result<KnowledgeGraphDTO.GraphEdge> createEdge(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestBody KnowledgeGraphDTO.CreateEdgeRequest request) {
        return Result.success(knowledgeGraphService.createEdge(UUID.fromString(workspaceId), request));
    }

    @DeleteMapping("/nodes/{nodeId}")
    @Operation(summary = "删除图谱节点及其关联关系")
    public Result<String> deleteNode(@PathVariable UUID nodeId) {
        knowledgeGraphService.deleteNode(nodeId);
        return Result.success("已删除");
    }
}
