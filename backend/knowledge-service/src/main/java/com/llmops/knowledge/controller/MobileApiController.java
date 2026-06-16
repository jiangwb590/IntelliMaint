package com.llmops.knowledge.controller;

import com.llmops.common.result.Result;
import com.llmops.knowledge.dto.mobile.*;
import com.llmops.knowledge.service.EquipmentService;
import com.llmops.knowledge.service.FaultCaseService;
import com.llmops.knowledge.service.MobileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * 移动端专用 API
 * 针对移动端场景优化的简化接口
 */
@Slf4j
@RestController
@RequestMapping("/mobile")
@RequiredArgsConstructor
@Tag(name = "Mobile API", description = "移动端专用接口")
public class MobileApiController {

    private final EquipmentService equipmentService;
    private final FaultCaseService faultCaseService;
    private final MobileService mobileService;

    // ================== 扫码功能 ==================

    @GetMapping("/scan/{code}")
    @Operation(summary = "扫码查询", description = "扫描设备二维码，返回设备信息和快捷操作")
    public Result<ScanResultDTO> scanCode(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @PathVariable String code) {
        ScanResultDTO result = equipmentService.scanCode(workspaceId, code);
        return Result.success(result);
    }

    // ================== 快速报修 ==================

    @PostMapping("/quick-repair")
    @Operation(summary = "快速报修", description = "移动端快速创建故障工单")
    public Result<QuickRepairResultDTO> quickRepair(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestHeader("X-User-Id") String userId,
            @RequestBody QuickRepairRequestDTO request) {
        QuickRepairResultDTO result = mobileService.quickRepair(workspaceId, userId, request);
        return Result.success(result);
    }

    // ================== 工单处理 ==================

    @GetMapping("/work-orders")
    @Operation(summary = "我的工单列表", description = "获取当前用户的待处理工单")
    public Result<List<WorkOrderSummaryDTO>> getMyWorkOrders(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestHeader("X-User-Id") String userId,
            @RequestParam(defaultValue = "pending") String status) {
        List<WorkOrderSummaryDTO> list = mobileService.getMyWorkOrders(workspaceId, userId, status);
        return Result.success(list);
    }

    @GetMapping("/work-orders/{id}")
    @Operation(summary = "工单详情", description = "获取工单详情，包含 SOP 和诊断信息")
    public Result<WorkOrderDetailDTO> getWorkOrderDetail(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @PathVariable UUID id) {
        WorkOrderDetailDTO detail = mobileService.getWorkOrderDetail(workspaceId, id);
        if (detail == null) {
            return Result.error(404, "工单不存在");
        }
        return Result.success(detail);
    }

    @PostMapping("/work-orders/{id}/complete")
    @Operation(summary = "完成工单", description = "提交工单处理结果")
    public Result<Void> completeWorkOrder(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") String userId,
            @RequestBody CompleteWorkOrderDTO request) {
        mobileService.completeWorkOrder(workspaceId, id, userId, request);
        return Result.success(null);
    }

    @PostMapping("/work-orders/{id}/update-sop")
    @Operation(summary = "更新 SOP 步骤", description = "更新 SOP 步骤完成状态")
    public Result<Void> updateSopStep(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @PathVariable UUID id,
            @RequestBody UpdateSopStepDTO request) {
        mobileService.updateSopStep(workspaceId, id, request);
        return Result.success(null);
    }

    // ================== 知识查询 ==================

    @GetMapping("/knowledge/search")
    @Operation(summary = "知识搜索", description = "移动端知识库搜索")
    public Result<List<KnowledgeSearchResultDTO>> searchKnowledge(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestParam String query,
            @RequestParam(defaultValue = "5") int limit) {
        List<KnowledgeSearchResultDTO> results = mobileService.searchKnowledge(workspaceId, query, limit);
        return Result.success(results);
    }

    @GetMapping("/knowledge/sop/{equipmentId}")
    @Operation(summary = "设备 SOP", description = "获取设备的维修 SOP")
    public Result<List<SopStepDTO>> getEquipmentSop(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @PathVariable UUID equipmentId) {
        List<SopStepDTO> steps = mobileService.getEquipmentSop(workspaceId, equipmentId);
        return Result.success(steps);
    }

    // ================== 设备档案 ==================

    @GetMapping("/equipment/{id}")
    @Operation(summary = "设备详情", description = "获取设备档案详情")
    public Result<EquipmentMobileDTO> getEquipmentDetail(
            @PathVariable UUID id) {
        EquipmentMobileDTO equipment = equipmentService.getDetailForMobile(id);
        if (equipment == null) {
            return Result.error(404, "设备不存在");
        }
        return Result.success(equipment);
    }

    @GetMapping("/equipment/{id}/history")
    @Operation(summary = "设备故障历史", description = "获取设备的故障历史记录")
    public Result<List<FaultHistoryDTO>> getEquipmentFaultHistory(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @PathVariable UUID id,
            @RequestParam(defaultValue = "10") int limit) {
        List<FaultHistoryDTO> history = mobileService.getEquipmentFaultHistory(workspaceId, id, limit);
        return Result.success(history);
    }

    // ================== 数据概览 ==================

    @GetMapping("/dashboard")
    @Operation(summary = "数据概览", description = "获取工作空间的数据概览仪表盘")
    public Result<DashboardDTO> getDashboardData(
            @RequestHeader("X-Workspace-Id") UUID workspaceId) {
        DashboardDTO dashboard = mobileService.getDashboardData(workspaceId);
        return Result.success(dashboard);
    }

    // ================== 告警中心 ==================

    @GetMapping("/alerts")
    @Operation(summary = "告警列表", description = "获取当前工作空间的告警信息")
    public Result<List<AlertDTO>> getAlerts(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestParam(defaultValue = "all") String level) {
        List<AlertDTO> alerts = mobileService.getAlerts(workspaceId, level);
        return Result.success(alerts);
    }

    // ================== 效能报表 ==================

    @GetMapping("/report/efficiency")
    @Operation(summary = "效能报表", description = "获取OEE趋势、产线对比、设备排名、故障分布等报表数据")
    public Result<MobileReportDTO> getEfficiencyReport(
            @RequestHeader("X-Workspace-Id") UUID workspaceId) {
        MobileReportDTO report = mobileService.getEfficiencyReport(workspaceId);
        return Result.success(report);
    }

    // ================== 统计数据 ==================

    @GetMapping("/stats")
    @Operation(summary = "个人统计", description = "获取当前用户的工作统计数据")
    public Result<UserStatsDTO> getUserStats(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestHeader("X-User-Id") String userId) {
        UserStatsDTO stats = mobileService.getUserStats(workspaceId, userId);
        return Result.success(stats);
    }
}
