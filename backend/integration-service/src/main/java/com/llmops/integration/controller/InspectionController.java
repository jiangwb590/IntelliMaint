package com.llmops.integration.controller;

import com.llmops.common.result.Result;
import com.llmops.integration.dto.InspectionDTO;
import com.llmops.integration.service.InspectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * 巡检管理控制器
 */
@Slf4j
@RestController
@RequestMapping("/inspection")
@RequiredArgsConstructor
@Tag(name = "巡检管理", description = "巡检路线、巡检记录、打卡检查API")
public class InspectionController {

    private final InspectionService inspectionService;

    // ==================== 路线管理 ====================

    @PostMapping("/routes")
    @Operation(summary = "创建巡检路线")
    public Result<InspectionDTO.RouteDetail> createRoute(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestBody InspectionDTO.CreateRouteRequest request) {
        return Result.success(inspectionService.createRoute(UUID.fromString(workspaceId), request));
    }

    @GetMapping("/routes")
    @Operation(summary = "获取巡检路线列表")
    public Result<List<InspectionDTO.RouteSummary>> getRoutes(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam(required = false) String status) {
        return Result.success(inspectionService.getRoutes(UUID.fromString(workspaceId), status));
    }

    @GetMapping("/routes/{routeId}")
    @Operation(summary = "获取巡检路线详情")
    public Result<InspectionDTO.RouteDetail> getRouteDetail(
            @PathVariable UUID routeId) {
        return Result.success(inspectionService.getRouteDetail(routeId));
    }

    @PutMapping("/routes/{routeId}")
    @Operation(summary = "更新巡检路线")
    public Result<InspectionDTO.RouteDetail> updateRoute(
            @PathVariable UUID routeId,
            @RequestBody InspectionDTO.CreateRouteRequest request) {
        return Result.success(inspectionService.updateRoute(routeId, request));
    }

    @PutMapping("/routes/{routeId}/publish")
    @Operation(summary = "发布巡检路线")
    public Result<InspectionDTO.RouteSummary> publishRoute(
            @PathVariable UUID routeId) {
        return Result.success(inspectionService.publishRoute(routeId));
    }

    // ==================== 巡检执行 ====================

    @PostMapping("/records")
    @Operation(summary = "开始巡检")
    public Result<InspectionDTO.RecordDetail> startInspection(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestHeader(value = "X-Username", required = false) String username,
            @RequestBody InspectionDTO.StartInspectionRequest request) {
        return Result.success(inspectionService.startInspection(
                UUID.fromString(workspaceId), username, request));
    }

    @GetMapping("/records")
    @Operation(summary = "获取巡检记录列表")
    public Result<List<InspectionDTO.RecordSummary>> getInspectionRecords(
            @RequestHeader("X-Workspace-Id") String workspaceId) {
        return Result.success(inspectionService.getInspectionRecords(UUID.fromString(workspaceId)));
    }

    @GetMapping("/records/my")
    @Operation(summary = "获取我的巡检记录")
    public Result<List<InspectionDTO.RecordSummary>> getMyInspections(
            @RequestHeader(value = "X-Username", required = false) String username,
            @RequestParam(required = false) String status) {
        return Result.success(inspectionService.getMyInspections(username, status));
    }

    @GetMapping("/records/{recordId}")
    @Operation(summary = "获取巡检详情")
    public Result<InspectionDTO.RecordDetail> getInspectionDetail(
            @PathVariable UUID recordId) {
        return Result.success(inspectionService.getInspectionDetail(recordId));
    }

    @PostMapping("/records/{recordId}/check")
    @Operation(summary = "打卡检查")
    public Result<InspectionDTO.CheckpointResultItem> checkCheckpoint(
            @PathVariable UUID recordId,
            @RequestBody InspectionDTO.CheckCheckpointRequest request) {
        return Result.success(inspectionService.checkCheckpoint(recordId, request));
    }

    @PostMapping("/records/{recordId}/abnormal")
    @Operation(summary = "异常上报")
    public Result<InspectionDTO.CheckpointResultItem> reportAbnormal(
            @PathVariable UUID recordId,
            @RequestBody InspectionDTO.ReportAbnormalRequest request) {
        return Result.success(inspectionService.reportAbnormal(recordId, request));
    }

    @PutMapping("/records/{recordId}/complete")
    @Operation(summary = "完成巡检")
    public Result<InspectionDTO.RecordDetail> completeInspection(
            @PathVariable UUID recordId) {
        return Result.success(inspectionService.completeInspection(recordId));
    }
}
