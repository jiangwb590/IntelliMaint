package com.llmops.ai.prompt.controller;

import com.llmops.ai.prompt.dto.*;
import com.llmops.ai.prompt.service.PromptService;
import com.llmops.common.result.PageResult;
import com.llmops.common.result.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Prompt管理控制器
 */
@RestController
@RequestMapping("/prompts")
@RequiredArgsConstructor
public class PromptController {

    private final PromptService promptService;

    /**
     * 创建Prompt模板
     */
    @PostMapping
    public Result<PromptTemplateDTO> createPrompt(
            @Valid @RequestBody CreatePromptRequest request,
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestHeader("X-User-Id") String userId) {
        return Result.success(promptService.createPrompt(
                request, UUID.fromString(workspaceId), UUID.fromString(userId)));
    }

    /**
     * 获取Prompt列表
     */
    @GetMapping
    public Result<PageResult<PromptTemplateDTO>> listPrompts(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var result = promptService.listPrompts(UUID.fromString(workspaceId), page, size);
        return Result.success(PageResult.of(
                page, size, result.getTotalElements(), result.getContent()));
    }

    /**
     * 获取Prompt详情
     */
    @GetMapping("/{templateId}")
    public Result<PromptTemplateDTO> getPrompt(@PathVariable UUID templateId) {
        return Result.success(promptService.getPrompt(templateId));
    }

    /**
     * 创建新版本
     */
    @PostMapping("/{templateId}/versions")
    public Result<PromptVersionDTO> createVersion(
            @PathVariable UUID templateId,
            @Valid @RequestBody CreateVersionRequest request,
            @RequestHeader("X-User-Id") String userId) {
        return Result.success(promptService.createVersion(
                templateId, request, UUID.fromString(userId)));
    }

    /**
     * 获取所有版本
     */
    @GetMapping("/{templateId}/versions")
    public Result<List<PromptVersionDTO>> getVersions(@PathVariable UUID templateId) {
        return Result.success(promptService.getVersions(templateId));
    }

    /**
     * 获取指定版本
     */
    @GetMapping("/{templateId}/versions/{version}")
    public Result<PromptVersionDTO> getVersion(
            @PathVariable UUID templateId,
            @PathVariable String version) {
        return Result.success(promptService.getVersion(templateId, version));
    }

    /**
     * 设置默认版本
     */
    @PostMapping("/{templateId}/versions/{version}/default")
    public Result<Void> setDefaultVersion(
            @PathVariable UUID templateId,
            @PathVariable String version) {
        promptService.setDefaultVersion(templateId, version);
        return Result.success();
    }

    /**
     * 对比两个版本
     */
    @GetMapping("/{templateId}/compare")
    public Result<PromptDiffDTO> compareVersions(
            @PathVariable UUID templateId,
            @RequestParam String v1,
            @RequestParam String v2) {
        return Result.success(promptService.compareVersions(templateId, v1, v2));
    }

    /**
     * 渲染Prompt
     */
    @PostMapping("/render")
    public Result<RenderPromptResponse> renderPrompt(
            @RequestBody RenderPromptRequest request) {
        return Result.success(promptService.renderPrompt(request));
    }

    /**
     * 更新流量分配（A/B测试）
     */
    @PostMapping("/{templateId}/traffic")
    public Result<Void> updateTrafficAllocation(
            @PathVariable UUID templateId,
            @RequestBody Map<String, Integer> versionPercentages) {
        promptService.updateTrafficAllocation(templateId, versionPercentages);
        return Result.success();
    }
}
