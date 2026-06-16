package com.llmops.knowledge.controller;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.Result;
import com.llmops.common.result.ResultCode;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.knowledge.dto.AdapterConfigDTO;
import com.llmops.knowledge.service.AdapterConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 数据源适配器配置接口
 */
@RestController
@RequestMapping("/sensor-adapters")
@RequiredArgsConstructor
@Tag(name = "数据源适配器", description = "传感器数据源适配器管理接口")
public class SensorAdapterController {

    private final AdapterConfigService configService;

    /**
     * 获取支持的适配器类型
     */
    @GetMapping("/types")
    @Operation(summary = "获取支持的适配器类型")
    public Result<List<Map<String, Object>>> getSupportedTypes() {
        return Result.success(configService.getSupportedTypes());
    }

    /**
     * 创建适配器配置
     */
    @PostMapping
    @Operation(summary = "创建适配器配置")
    public Result<AdapterConfigDTO> createConfig(@RequestBody AdapterConfigDTO dto) {
        var workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(configService.createConfig(workspaceId, dto));
    }

    /**
     * 更新适配器配置
     */
    @PutMapping("/{id}")
    @Operation(summary = "更新适配器配置")
    public Result<AdapterConfigDTO> updateConfig(
            @PathVariable UUID id,
            @RequestBody AdapterConfigDTO dto
    ) {
        return Result.success(configService.updateConfig(id, dto));
    }

    /**
     * 删除适配器配置
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除适配器配置")
    public Result<Void> deleteConfig(@PathVariable UUID id) {
        configService.deleteConfig(id);
        return Result.success();
    }

    /**
     * 获取适配器配置详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "获取适配器配置详情")
    public Result<AdapterConfigDTO> getConfig(@PathVariable UUID id) {
        return Result.success(configService.getConfig(id));
    }

    /**
     * 获取适配器配置列表
     */
    @GetMapping
    @Operation(summary = "获取适配器配置列表")
    public Result<List<AdapterConfigDTO>> listConfigs() {
        var workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(configService.listConfigs(workspaceId));
    }

    /**
     * 启动适配器
     */
    @PostMapping("/{id}/start")
    @Operation(summary = "启动适配器")
    public Result<Void> startAdapter(@PathVariable UUID id) {
        try {
            configService.startAdapter(id);
        } catch (Exception e) {
            throw new BusinessException(ResultCode.ERROR, "启动失败: " + e.getMessage());
        }
        return Result.success();
    }

    /**
     * 停止适配器
     */
    @PostMapping("/{id}/stop")
    @Operation(summary = "停止适配器")
    public Result<Void> stopAdapter(@PathVariable UUID id) {
        configService.stopAdapter(id);
        return Result.success();
    }

    /**
     * 获取适配器状态
     */
    @GetMapping("/{id}/status")
    @Operation(summary = "获取适配器状态")
    public Result<Map<String, Object>> getAdapterStatus(@PathVariable UUID id) {
        return Result.success(configService.getAdapterStatus(id));
    }

    /**
     * 获取所有适配器状态
     */
    @GetMapping("/status")
    @Operation(summary = "获取所有适配器状态")
    public Result<Map<String, Map<String, Object>>> getAllAdapterStatus() {
        var workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(configService.getAllAdapterStatus(workspaceId));
    }
}
