package com.llmops.ai.controller;

import com.llmops.ai.dto.CreateLlmConfigRequest;
import com.llmops.ai.dto.LlmConfigDTO;
import com.llmops.ai.service.LlmConfigService;
import com.llmops.common.result.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * LLM 配置 Controller
 */
@Slf4j
@RestController
@RequestMapping("/llm-configs")
@RequiredArgsConstructor
public class LlmConfigController {

    private final LlmConfigService llmConfigService;

    /**
     * 获取支持的 LLM 提供商列表
     */
    @GetMapping("/providers")
    public Result<List<LlmConfigDTO.ProviderInfo>> getSupportedProviders() {
        return Result.success(llmConfigService.getSupportedProviders());
    }

    /**
     * 获取工作空间的 LLM 配置列表
     */
    @GetMapping
    public Result<List<LlmConfigDTO>> listConfigs(
            @RequestHeader("X-Workspace-Id") UUID workspaceId) {
        return Result.success(llmConfigService.listConfigs(workspaceId));
    }

    /**
     * 获取工作空间的启用的 LLM 配置
     */
    @GetMapping("/enabled")
    public Result<List<LlmConfigDTO>> listEnabledConfigs(
            @RequestHeader("X-Workspace-Id") UUID workspaceId) {
        return Result.success(llmConfigService.listEnabledConfigs(workspaceId));
    }

    /**
     * 获取工作空间的默认 LLM 配置
     */
    @GetMapping("/default")
    public Result<LlmConfigDTO> getDefaultConfig(
            @RequestHeader("X-Workspace-Id") UUID workspaceId) {
        return Result.success(llmConfigService.getDefaultConfig(workspaceId));
    }

    /**
     * 获取 LLM 配置详情
     */
    @GetMapping("/{id}")
    public Result<LlmConfigDTO> getConfig(@PathVariable UUID id) {
        return Result.success(llmConfigService.getConfig(id));
    }

    /**
     * 创建 LLM 配置
     */
    @PostMapping
    public Result<LlmConfigDTO> createConfig(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestBody CreateLlmConfigRequest request) {
        return Result.success(llmConfigService.createConfig(workspaceId, request, userId));
    }

    /**
     * 更新 LLM 配置
     */
    @PutMapping("/{id}")
    public Result<LlmConfigDTO> updateConfig(
            @PathVariable UUID id,
            @RequestBody CreateLlmConfigRequest request) {
        return Result.success(llmConfigService.updateConfig(id, request));
    }

    /**
     * 删除 LLM 配置
     */
    @DeleteMapping("/{id}")
    public Result<Void> deleteConfig(@PathVariable UUID id) {
        llmConfigService.deleteConfig(id);
        return Result.success();
    }

    /**
     * 设置默认配置
     */
    @PostMapping("/{id}/set-default")
    public Result<Void> setDefaultConfig(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @PathVariable UUID id) {
        llmConfigService.setDefaultConfig(workspaceId, id);
        return Result.success();
    }
}