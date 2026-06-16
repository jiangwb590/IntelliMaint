package com.llmops.integration.controller;

import com.llmops.common.result.Result;
import com.llmops.integration.dto.DigitalTwinDTO;
import com.llmops.integration.service.DigitalTwinService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * 设备数字孪生控制器
 */
@Slf4j
@RestController
@RequestMapping("/digital-twin")
@RequiredArgsConstructor
@Tag(name = "设备数字孪生", description = "设备数字孪生可视化API")
public class DigitalTwinController {

    private final DigitalTwinService digitalTwinService;

    /**
     * 获取设备数字孪生视图数据
     */
    @GetMapping("/{equipmentId}")
    @Operation(summary = "获取设备数字孪生视图")
    public Result<DigitalTwinDTO.TwinViewData> getTwinView(
            @PathVariable UUID equipmentId,
            @RequestHeader("X-Workspace-Id") String workspaceId) {
        return Result.success(digitalTwinService.getTwinView(equipmentId, workspaceId));
    }

    /**
     * 获取传感器位置配置
     */
    @GetMapping("/{equipmentId}/positions")
    @Operation(summary = "获取传感器位置配置")
    public Result<List<DigitalTwinDTO.SensorPosition>> getSensorPositions(
            @PathVariable UUID equipmentId) {
        return Result.success(digitalTwinService.getSensorPositions(equipmentId));
    }

    /**
     * 批量设置传感器位置
     */
    @PutMapping("/positions")
    @Operation(summary = "批量设置传感器位置")
    public Result<List<DigitalTwinDTO.SensorPosition>> batchSetPositions(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestBody DigitalTwinDTO.BatchPositionRequest request) {
        return Result.success(digitalTwinService.batchSetPositions(UUID.fromString(workspaceId), request));
    }
}
