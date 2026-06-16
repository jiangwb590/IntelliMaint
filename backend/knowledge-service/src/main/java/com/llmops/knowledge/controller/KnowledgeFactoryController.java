package com.llmops.knowledge.controller;

import com.llmops.common.result.Result;
import com.llmops.knowledge.dto.*;
import com.llmops.knowledge.service.KnowledgeFactoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * AI知识工厂控制器
 */
@Slf4j
@RestController
@RequestMapping("/knowledge-factory")
@RequiredArgsConstructor
@Tag(name = "AI知识工厂", description = "AI知识自动化生产相关API")
public class KnowledgeFactoryController {

    private final KnowledgeFactoryService knowledgeFactoryService;

    /**
     * 获取知识工厂统计数据
     */
    @GetMapping("/stats")
    @Operation(summary = "获取知识工厂统计")
    public Result<KnowledgeFactoryStatsDTO> getStats(
            @RequestHeader("X-Workspace-Id") String workspaceId) {
        return Result.success(knowledgeFactoryService.getStats(UUID.fromString(workspaceId)));
    }

    /**
     * 获取知识来源列表
     */
    @GetMapping("/sources")
    @Operation(summary = "获取知识来源列表")
    public Result<List<KnowledgeSourceDTO>> getSources(
            @RequestHeader("X-Workspace-Id") String workspaceId) {
        return Result.success(knowledgeFactoryService.getSources(UUID.fromString(workspaceId)));
    }

    /**
     * 获取AI处理结果
     */
    @GetMapping("/process-results")
    @Operation(summary = "获取AI处理结果")
    public Result<List<KnowledgeProcessResultDTO>> getProcessResults(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "10") int limit) {
        return Result.success(knowledgeFactoryService.getProcessResults(
                UUID.fromString(workspaceId), status, limit));
    }

    /**
     * 获取生成的知识条目
     */
    @GetMapping("/generated")
    @Operation(summary = "获取生成的知识条目")
    public Result<List<GeneratedKnowledgeDTO>> getGeneratedKnowledge(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "10") int limit) {
        return Result.success(knowledgeFactoryService.getGeneratedKnowledge(
                UUID.fromString(workspaceId), type, limit));
    }

    /**
     * 确认知识入库
     */
    @PostMapping("/confirm/{resultId}")
    @Operation(summary = "确认知识入库")
    public Result<Boolean> confirmKnowledge(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable String resultId) {
        return Result.success(knowledgeFactoryService.confirmKnowledge(
                UUID.fromString(workspaceId), resultId));
    }

    /**
     * 忽略处理结果
     */
    @PostMapping("/ignore/{resultId}")
    @Operation(summary = "忽略处理结果")
    public Result<Boolean> ignoreResult(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable String resultId) {
        return Result.success(knowledgeFactoryService.ignoreResult(
                UUID.fromString(workspaceId), resultId));
    }

    /**
     * 获取SOP预览
     */
    @GetMapping("/sop-preview/{resultId}")
    @Operation(summary = "获取SOP预览")
    public Result<Map<String, Object>> getSopPreview(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable String resultId) {
        // 模拟SOP预览数据
        Map<String, Object> sop = Map.of(
                "title", "主轴轴承更换",
                "estimatedMinutes", 30,
                "steps", List.of(
                        Map.of("sequence", 1, "description", "停机断电，挂警示牌"),
                        Map.of("sequence", 2, "description", "拆卸主轴端盖，取出主轴"),
                        Map.of("sequence", 3, "description", "使用拉马拆卸旧轴承"),
                        Map.of("sequence", 4, "description", "安装新轴承（型号6205-2RS）"),
                        Map.of("sequence", 5, "description", "回装主轴，调整间隙")
                )
        );
        return Result.success(sop);
    }
}
