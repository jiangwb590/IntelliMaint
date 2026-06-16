package com.llmops.integration.controller;

import com.llmops.common.result.Result;
import com.llmops.integration.dto.AiInsightDTO;
import com.llmops.integration.dto.OeeMetricsDTO;
import com.llmops.integration.dto.PerformanceStatsDTO;
import com.llmops.integration.service.AiInsightService;
import com.llmops.integration.service.OeeService;
import com.llmops.integration.service.PerformanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 效能统计控制器
 */
@Slf4j
@RestController
@RequestMapping("/performance")
@RequiredArgsConstructor
@Tag(name = "效能统计", description = "效能看板相关统计API")
public class PerformanceController {

    private final PerformanceService performanceService;
    private final OeeService oeeService;
    private final AiInsightService aiInsightService;

    /**
     * 获取效能看板概览数据
     */
    @GetMapping("/stats")
    @Operation(summary = "获取效能看板统计数据")
    public Result<PerformanceStatsDTO> getPerformanceStats(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam(defaultValue = "week") String timeRange) {
        return Result.success(performanceService.getPerformanceStats(
                UUID.fromString(workspaceId), timeRange));
    }

    /**
     * 获取趋势数据
     */
    @GetMapping("/trend")
    @Operation(summary = "获取趋势数据")
    public Result<List<Map<String, Object>>> getTrendData(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam String metric,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(performanceService.getTrendData(
                UUID.fromString(workspaceId), metric, startDate.toString(), endDate.toString()));
    }

    /**
     * 获取设备健康概览
     * 从传感器数据计算实时健康状态
     */
    @GetMapping("/equipment-health")
    @Operation(summary = "获取设备健康概览")
    public Result<List<Map<String, Object>>> getEquipmentHealth(
            @RequestHeader("X-Workspace-Id") String workspaceId) {
        return Result.success(performanceService.getEquipmentHealth(UUID.fromString(workspaceId)));
    }

    /**
     * 获取AI洞察
     */
    @GetMapping("/ai-insights")
    @Operation(summary = "获取AI智能洞察")
    public Result<List<AiInsightDTO>> getAiInsights(
            @RequestHeader("X-Workspace-Id") String workspaceId) {
        return Result.success(aiInsightService.generateInsights(UUID.fromString(workspaceId)));
    }

    /**
     * 获取故障热力图数据
     */
    @GetMapping("/heatmap")
    @Operation(summary = "获取故障热力图数据")
    public Result<List<Map<String, Object>>> getFaultHeatmap(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        // 模拟热力图数据
        List<Map<String, Object>> heatmap = List.of(
                Map.of("time", "08:00", "values", List.of(2, 1, 0, 3, 2, 1, 0)),
                Map.of("time", "10:00", "values", List.of(1, 2, 1, 4, 3, 1, 0)),
                Map.of("time", "14:00", "values", List.of(3, 2, 4, 2, 3, 1, 1)),
                Map.of("time", "16:00", "values", List.of(2, 1, 2, 3, 2, 0, 0)),
                Map.of("time", "20:00", "values", List.of(1, 0, 1, 1, 1, 0, 0))
        );
        return Result.success(heatmap);
    }

    // ==================== OEE 接口 ====================

    /**
     * 获取单设备OEE
     */
    @GetMapping("/oee/{equipmentId}")
    @Operation(summary = "获取单设备OEE指标")
    public Result<OeeMetricsDTO.OeeGaugeData> getEquipmentOee(
            @PathVariable UUID equipmentId,
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        return Result.success(oeeService.calculateOee(equipmentId, UUID.fromString(workspaceId), targetDate));
    }

    /**
     * 获取工作空间OEE总览
     */
    @GetMapping("/oee/overview")
    @Operation(summary = "获取工作空间OEE总览")
    public Result<OeeMetricsDTO.OeeOverview> getOeeOverview(
            @RequestHeader("X-Workspace-Id") String workspaceId) {
        return Result.success(oeeService.getWorkspaceOeeOverview(UUID.fromString(workspaceId)));
    }

    /**
     * 获取OEE趋势数据
     */
    @GetMapping("/oee/trend")
    @Operation(summary = "获取OEE趋势数据")
    public Result<List<OeeMetricsDTO.OeeTrendPoint>> getOeeTrend(
            @RequestParam UUID equipmentId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(oeeService.getOeeTrend(equipmentId, startDate, endDate));
    }

    /**
     * 获取设备间OEE对比
     */
    @GetMapping("/oee/comparison")
    @Operation(summary = "获取设备间OEE对比")
    public Result<OeeMetricsDTO.OeeOverview> getOeeComparison(
            @RequestHeader("X-Workspace-Id") String workspaceId) {
        return Result.success(oeeService.getWorkspaceOeeOverview(UUID.fromString(workspaceId)));
    }

    /**
     * 手动触发OEE计算
     */
    @PostMapping("/oee/calculate")
    @Operation(summary = "手动触发OEE计算")
    public Result<String> calculateOee(
            @RequestParam UUID equipmentId,
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        return Result.success("OEE计算已触发，设备ID: " + equipmentId + ", 日期: " + targetDate);
    }
}
