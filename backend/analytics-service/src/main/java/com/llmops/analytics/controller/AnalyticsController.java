package com.llmops.analytics.controller;

import com.llmops.analytics.dto.*;
import com.llmops.analytics.service.AnalyticsService;
import com.llmops.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

/**
 * 统计分析控制器
 * 提供工作空间级别和应用级别的统计分析API
 */
@RestController
@RequestMapping("/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    // ========== 工作空间级别统计 ==========

    /**
     * 获取工作空间仪表板概览数据
     */
    @GetMapping("/dashboard/overview")
    public Result<DashboardOverviewDTO> getDashboardOverview(
            @RequestHeader("X-Workspace-Id") String workspaceId) {
        return Result.success(analyticsService.getDashboardOverview(UUID.fromString(workspaceId)));
    }

    /**
     * 获取 Token 使用趋势
     */
    @GetMapping("/tokens/trend")
    public Result<TimeSeriesDataDTO> getTokenUsageTrend(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(analyticsService.getTokenUsageTrend(
                UUID.fromString(workspaceId), startDate, endDate));
    }

    /**
     * 获取 API 调用趋势
     */
    @GetMapping("/api-calls/trend")
    public Result<TimeSeriesDataDTO> getApiCallsTrend(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(analyticsService.getApiCallsTrend(
                UUID.fromString(workspaceId), startDate, endDate));
    }

    /**
     * 获取活跃用户趋势
     */
    @GetMapping("/active-users/trend")
    public Result<TimeSeriesDataDTO> getActiveUserTrend(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(analyticsService.getActiveUserTrend(
                UUID.fromString(workspaceId), startDate, endDate));
    }

    /**
     * 获取模型使用统计
     */
    @GetMapping("/models/usage")
    public Result<ModelUsageDTO> getModelUsageStats(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(analyticsService.getModelUsageStats(
                UUID.fromString(workspaceId), startDate, endDate));
    }

    /**
     * 获取对话统计
     */
    @GetMapping("/conversations/stats")
    public Result<ConversationStatsDTO> getConversationStats(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(analyticsService.getConversationStats(
                UUID.fromString(workspaceId), null, startDate, endDate));
    }

    /**
     * 获取对话趋势
     */
    @GetMapping("/conversations/trend")
    public Result<TimeSeriesDataDTO> getConversationTrend(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(analyticsService.getConversationTrend(
                UUID.fromString(workspaceId), null, startDate, endDate));
    }

    /**
     * 获取成本统计
     */
    @GetMapping("/cost/stats")
    public Result<CostStatsDTO> getCostStats(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(analyticsService.getCostStats(
                UUID.fromString(workspaceId), null, startDate, endDate));
    }

    // ========== 应用级别统计 ==========

    /**
     * 获取应用仪表板概览
     */
    @GetMapping("/apps/{appId}/overview")
    public Result<DashboardOverviewDTO> getAppDashboardOverview(
            @PathVariable UUID appId,
            @RequestHeader("X-Workspace-Id") String workspaceId) {
        return Result.success(analyticsService.getAppDashboardOverview(
                UUID.fromString(workspaceId), appId));
    }

    /**
     * 获取应用 Token 使用趋势
     */
    @GetMapping("/apps/{appId}/tokens/trend")
    public Result<TimeSeriesDataDTO> getAppTokenUsageTrend(
            @PathVariable UUID appId,
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(analyticsService.getAppTokenUsageTrend(
                UUID.fromString(workspaceId), appId, startDate, endDate));
    }

    /**
     * 获取应用 API 调用趋势
     */
    @GetMapping("/apps/{appId}/api-calls/trend")
    public Result<TimeSeriesDataDTO> getAppApiCallsTrend(
            @PathVariable UUID appId,
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(analyticsService.getAppApiCallsTrend(
                UUID.fromString(workspaceId), appId, startDate, endDate));
    }

    /**
     * 获取应用活跃用户趋势
     */
    @GetMapping("/apps/{appId}/active-users/trend")
    public Result<TimeSeriesDataDTO> getAppActiveUserTrend(
            @PathVariable UUID appId,
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(analyticsService.getAppActiveUserTrend(
                UUID.fromString(workspaceId), appId, startDate, endDate));
    }

    /**
     * 获取应用模型使用统计
     */
    @GetMapping("/apps/{appId}/models/usage")
    public Result<ModelUsageDTO> getAppModelUsageStats(
            @PathVariable UUID appId,
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(analyticsService.getAppModelUsageStats(
                UUID.fromString(workspaceId), appId, startDate, endDate));
    }

    /**
     * 获取应用对话统计
     */
    @GetMapping("/apps/{appId}/conversations/stats")
    public Result<ConversationStatsDTO> getAppConversationStats(
            @PathVariable UUID appId,
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(analyticsService.getConversationStats(
                UUID.fromString(workspaceId), appId, startDate, endDate));
    }

    /**
     * 获取应用对话趋势
     */
    @GetMapping("/apps/{appId}/conversations/trend")
    public Result<TimeSeriesDataDTO> getAppConversationTrend(
            @PathVariable UUID appId,
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(analyticsService.getConversationTrend(
                UUID.fromString(workspaceId), appId, startDate, endDate));
    }

    /**
     * 获取应用成本统计
     */
    @GetMapping("/apps/{appId}/cost/stats")
    public Result<CostStatsDTO> getAppCostStats(
            @PathVariable UUID appId,
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(analyticsService.getCostStats(
                UUID.fromString(workspaceId), appId, startDate, endDate));
    }

    /**
     * 获取应用用户活动统计
     */
    @GetMapping("/apps/{appId}/users/activity")
    public Result<UserActivityDTO> getAppUserActivityStats(
            @PathVariable UUID appId,
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(analyticsService.getUserActivityStats(
                UUID.fromString(workspaceId), appId, startDate, endDate));
    }

    /**
     * 获取应用插件使用统计
     */
    @GetMapping("/apps/{appId}/plugins/usage")
    public Result<PluginUsageDTO> getAppPluginUsageStats(
            @PathVariable UUID appId,
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(analyticsService.getPluginUsageStats(
                UUID.fromString(workspaceId), appId, startDate, endDate));
    }
}
