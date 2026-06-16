package com.llmops.knowledge.controller;

import com.llmops.common.result.Result;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.knowledge.dto.PredictionThresholdConfigDTO;
import com.llmops.knowledge.service.PredictionThresholdService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 预测性维护阈值配置接口
 */
@RestController
@RequestMapping("/prediction/threshold-config")
@RequiredArgsConstructor
@Tag(name = "预测阈值配置", description = "预测性维护阈值配置管理")
public class PredictionThresholdController {

    private final PredictionThresholdService thresholdService;

    @GetMapping
    @Operation(summary = "获取预测阈值配置列表")
    public Result<List<PredictionThresholdConfigDTO>> list() {
        var workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(thresholdService.getConfigs(workspaceId));
    }

    @GetMapping("/{equipmentType}")
    @Operation(summary = "获取指定设备类型预测阈值配置")
    public Result<PredictionThresholdConfigDTO> get(@PathVariable String equipmentType) {
        var workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(thresholdService.getConfig(workspaceId, equipmentType));
    }

    @PostMapping
    @Operation(summary = "创建预测阈值配置", description = "为指定设备类型创建阈值配置，设备类型不能重复")
    public Result<PredictionThresholdConfigDTO> create(
            @RequestBody PredictionThresholdService.CreatePredictionThresholdRequest body
    ) {
        var workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(thresholdService.createConfig(workspaceId, body.getEquipmentType(), body));
    }

    @PutMapping("/{equipmentType}")
    @Operation(summary = "更新预测阈值配置", description = "仅更新请求体中非null的字段")
    public Result<Void> update(
            @PathVariable String equipmentType,
            @RequestBody PredictionThresholdService.UpdatePredictionThresholdRequest body
    ) {
        var workspaceId = AppRequestContextHolder.requireWorkspaceId();
        thresholdService.updateConfig(workspaceId, equipmentType, body);
        return Result.success();
    }

    @DeleteMapping("/{equipmentType}")
    @Operation(summary = "删除预测阈值配置", description = "不允许删除DEFAULT配置")
    public Result<Void> delete(@PathVariable String equipmentType) {
        var workspaceId = AppRequestContextHolder.requireWorkspaceId();
        thresholdService.deleteConfig(workspaceId, equipmentType);
        return Result.success();
    }
}
