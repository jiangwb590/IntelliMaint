package com.llmops.integration.controller;

import com.llmops.common.result.Result;
import com.llmops.integration.dto.FactoryMapDTO;
import com.llmops.integration.dto.FactoryMapDTO.*;
import com.llmops.integration.service.FactoryMapService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * 工厂地图控制器
 */
@Slf4j
@RestController
@RequestMapping("/factory-map")
@RequiredArgsConstructor
@Tag(name = "工厂地图", description = "车间地图可视化API")
public class FactoryMapController {

    private final FactoryMapService factoryMapService;

    // ==================== 概览与视图 ====================

    @GetMapping("/overview")
    @Operation(summary = "获取工厂概览")
    public Result<FactoryOverviewDTO> getOverview(
            @RequestHeader("X-Workspace-Id") String workspaceId) {
        return Result.success(factoryMapService.getOverview(UUID.fromString(workspaceId)));
    }

    @GetMapping("/view/{floorId}")
    @Operation(summary = "获取楼层地图完整视图")
    public Result<FactoryMapViewDTO> getFloorView(
            @PathVariable UUID floorId,
            @RequestHeader("X-Workspace-Id") String workspaceId) {
        return Result.success(factoryMapService.getFloorView(floorId, UUID.fromString(workspaceId)));
    }

    // ==================== 车间管理 ====================

    @GetMapping("/workshops")
    @Operation(summary = "获取车间列表")
    public Result<List<WorkshopDTO>> getWorkshops(
            @RequestHeader("X-Workspace-Id") String workspaceId) {
        return Result.success(factoryMapService.getWorkshops(UUID.fromString(workspaceId)));
    }

    @GetMapping("/workshops/{id}")
    @Operation(summary = "获取车间详情")
    public Result<WorkshopDTO> getWorkshopDetail(@PathVariable UUID id) {
        return Result.success(factoryMapService.getWorkshopDetail(id));
    }

    @PostMapping("/workshops")
    @Operation(summary = "创建车间")
    public Result<WorkshopDTO> createWorkshop(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestBody WorkshopCreateDTO dto) {
        return Result.success(factoryMapService.createWorkshop(UUID.fromString(workspaceId), dto));
    }

    @PutMapping("/workshops/{id}")
    @Operation(summary = "更新车间")
    public Result<WorkshopDTO> updateWorkshop(
            @PathVariable UUID id,
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestBody WorkshopUpdateDTO dto) {
        return Result.success(factoryMapService.updateWorkshop(id, UUID.fromString(workspaceId), dto));
    }

    @DeleteMapping("/workshops/{id}")
    @Operation(summary = "删除车间")
    public Result<Void> deleteWorkshop(@PathVariable UUID id) {
        factoryMapService.deleteWorkshop(id);
        return Result.success(null);
    }

    @PutMapping("/workshops/{id}/floor-plan")
    @Operation(summary = "更新车间平面图")
    public Result<WorkshopDTO> updateWorkshopFloorPlan(
            @PathVariable UUID id,
            @RequestBody FloorPlanUploadDTO dto) {
        return Result.success(factoryMapService.updateWorkshopFloorPlan(id, dto));
    }

    // ==================== 楼层管理 ====================

    @GetMapping("/workshops/{workshopId}/floors")
    @Operation(summary = "获取楼层列表")
    public Result<List<FloorDTO>> getFloors(@PathVariable UUID workshopId) {
        return Result.success(factoryMapService.getFloors(workshopId));
    }

    @PostMapping("/workshops/{workshopId}/floors")
    @Operation(summary = "创建楼层")
    public Result<FloorDTO> createFloor(
            @PathVariable UUID workshopId,
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestBody FloorCreateDTO dto) {
        return Result.success(factoryMapService.createFloor(workshopId, UUID.fromString(workspaceId), dto));
    }

    @PutMapping("/floors/{id}")
    @Operation(summary = "更新楼层")
    public Result<FloorDTO> updateFloor(
            @PathVariable UUID id,
            @RequestBody FloorUpdateDTO dto) {
        return Result.success(factoryMapService.updateFloor(id, dto));
    }

    @DeleteMapping("/floors/{id}")
    @Operation(summary = "删除楼层")
    public Result<Void> deleteFloor(@PathVariable UUID id) {
        factoryMapService.deleteFloor(id);
        return Result.success(null);
    }

    @PutMapping("/floors/{id}/floor-plan")
    @Operation(summary = "更新楼层平面图")
    public Result<FloorDTO> updateFloorPlan(
            @PathVariable UUID id,
            @RequestBody FloorPlanUploadDTO dto) {
        return Result.success(factoryMapService.updateFloorPlan(id, dto));
    }

    // ==================== 设备位置管理 ====================

    @GetMapping("/floors/{floorId}/positions")
    @Operation(summary = "获取楼层设备位置列表")
    public Result<List<EquipmentMarkerDTO>> getPositions(@PathVariable UUID floorId) {
        return Result.success(factoryMapService.getPositions(floorId));
    }

    @PostMapping("/floors/{floorId}/positions")
    @Operation(summary = "添加设备到楼层")
    public Result<EquipmentMarkerDTO> addPosition(
            @PathVariable UUID floorId,
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestBody PositionCreateDTO dto) {
        return Result.success(factoryMapService.addPosition(floorId, UUID.fromString(workspaceId), dto));
    }

    @PutMapping("/positions/{id}")
    @Operation(summary = "更新设备位置")
    public Result<EquipmentMarkerDTO> updatePosition(
            @PathVariable UUID id,
            @RequestBody PositionUpdateDTO dto) {
        return Result.success(factoryMapService.updatePosition(id, dto));
    }

    @DeleteMapping("/positions/{id}")
    @Operation(summary = "移除设备位置")
    public Result<Void> removePosition(@PathVariable UUID id) {
        factoryMapService.removePosition(id);
        return Result.success(null);
    }

    @PutMapping("/positions/batch")
    @Operation(summary = "批量更新设备位置（拖拽保存）")
    public Result<List<EquipmentMarkerDTO>> batchUpdatePositions(
            @RequestBody BatchPositionUpdateDTO dto) {
        return Result.success(factoryMapService.batchUpdatePositions(dto));
    }

    @PostMapping("/floors/{floorId}/auto-layout")
    @Operation(summary = "自动布局")
    public Result<List<EquipmentMarkerDTO>> autoLayout(
            @PathVariable UUID floorId,
            @RequestHeader("X-Workspace-Id") String workspaceId) {
        return Result.success(factoryMapService.autoLayout(floorId, UUID.fromString(workspaceId)));
    }
}
