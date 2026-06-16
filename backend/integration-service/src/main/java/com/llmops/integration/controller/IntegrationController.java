package com.llmops.integration.controller;

import com.llmops.common.result.Result;
import com.llmops.integration.connector.Connector;
import com.llmops.integration.dto.SyncResult;
import com.llmops.integration.entity.IntegrationConfig;
import com.llmops.integration.repository.IntegrationConfigRepository;
import com.llmops.integration.service.ConnectorManager;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 系统集成 API
 */
@Slf4j
@RestController
@RequestMapping("/integrations")
@RequiredArgsConstructor
@Tag(name = "Integration API", description = "系统集成管理接口")
public class IntegrationController {

    private final ConnectorManager connectorManager;
    private final IntegrationConfigRepository configRepository;

    // ================== 连接器配置管理 ==================

    @PostMapping
    @Operation(summary = "创建连接器配置")
    public Result<IntegrationConfig> createConfig(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestBody IntegrationConfig config) {
        config.setWorkspaceId(workspaceId);
        config.setStatus(IntegrationConfig.ConnectorStatus.INACTIVE);
        IntegrationConfig saved = configRepository.save(config);
        return Result.success(saved);
    }

    @GetMapping
    @Operation(summary = "获取工作空间所有连接器配置")
    public Result<List<IntegrationConfig>> listConfigs(
            @RequestHeader("X-Workspace-Id") UUID workspaceId) {
        List<IntegrationConfig> configs = configRepository.findByWorkspaceId(workspaceId);
        return Result.success(configs);
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取连接器配置详情")
    public Result<IntegrationConfig> getConfig(@PathVariable UUID id) {
        return configRepository.findById(id)
                .map(Result::success)
                .orElse(Result.error(404, "Connector config not found"));
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新连接器配置")
    public Result<IntegrationConfig> updateConfig(
            @PathVariable UUID id,
            @RequestBody IntegrationConfig config) {
        return configRepository.findById(id)
                .map(existing -> {
                    existing.setName(config.getName());
                    existing.setConfig(config.getConfig());
                    existing.setSyncIntervalSeconds(config.getSyncIntervalSeconds());
                    existing.setEnabled(config.getEnabled());
                    existing.setDescription(config.getDescription());
                    return Result.success(configRepository.save(existing));
                })
                .orElse(Result.error(404, "Connector config not found"));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除连接器配置")
    public Result<Void> deleteConfig(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @PathVariable UUID id) {
        connectorManager.deleteConnector(workspaceId, id);
        configRepository.deleteById(id);
        return Result.success(null);
    }

    // ================== 连接器操作 ==================

    @PostMapping("/{id}/activate")
    @Operation(summary = "激活连接器")
    public Result<IntegrationConfig> activateConnector(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @PathVariable UUID id) {
        return configRepository.findById(id)
                .map(config -> {
                    connectorManager.createConnector(workspaceId, config);
                    return Result.success(config);
                })
                .orElse(Result.error(404, "Connector config not found"));
    }

    @PostMapping("/{id}/deactivate")
    @Operation(summary = "停用连接器")
    public Result<Void> deactivateConnector(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @PathVariable UUID id) {
        connectorManager.deleteConnector(workspaceId, id);
        return Result.success(null);
    }

    @PostMapping("/{id}/test")
    @Operation(summary = "测试连接")
    public Result<Boolean> testConnection(@PathVariable UUID id) {
        boolean result = connectorManager.testConnection(id);
        return Result.success(result);
    }

    @PostMapping("/{id}/sync")
    @Operation(summary = "手动触发同步")
    public Result<SyncResult> syncNow(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "INCREMENTAL") String syncType) {
        Connector.SyncType type = Connector.SyncType.valueOf(syncType.toUpperCase());
        SyncResult result = connectorManager.syncNow(id, type);
        return Result.success(result);
    }

    @GetMapping("/{id}/status")
    @Operation(summary = "获取连接器状态")
    public Result<Map<String, Object>> getConnectorStatus(@PathVariable UUID id) {
        Connector.ConnectorStatus status = connectorManager.getConnectorStatus(id)
                .orElse(null);
        
        IntegrationConfig config = configRepository.findById(id).orElse(null);
        
        Map<String, Object> result = Map.of(
                "connectorId", id,
                "status", status != null ? status.name() : "NOT_FOUND",
                "config", config != null ? Map.of(
                        "name", config.getName(),
                        "type", config.getConnectorType().name(),
                        "lastSyncAt", config.getLastSyncAt() != null ? config.getLastSyncAt().toString() : null,
                        "lastSyncCount", config.getLastSyncCount() != null ? config.getLastSyncCount() : 0
                ) : Map.of()
        );
        
        return Result.success(result);
    }

    // ================== 统计信息 ==================

    @GetMapping("/stats")
    @Operation(summary = "获取连接器统计信息")
    public Result<Map<String, Object>> getStats(
            @RequestHeader("X-Workspace-Id") UUID workspaceId) {
        Map<String, Object> stats = connectorManager.getRegistryStats();
        List<IntegrationConfig> configs = configRepository.findByWorkspaceId(workspaceId);
        stats.put("workspaceConfigs", configs.size());
        return Result.success(stats);
    }
}
