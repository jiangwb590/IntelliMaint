package com.llmops.workflow.controller;

import com.llmops.common.result.Result;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.workflow.dto.WorkflowVersionDTO;
import com.llmops.workflow.service.WorkflowVersionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * 工作流版本控制器
 */
@Tag(name = "工作流版本管理", description = "工作流版本相关接口")
@RestController
@RequestMapping("/workflows/{workflowId}/versions")
@RequiredArgsConstructor
public class WorkflowVersionController {

    private final WorkflowVersionService versionService;

    @Operation(summary = "创建新版本")
    @PostMapping
    public Result<WorkflowVersionDTO> createVersion(
            @PathVariable UUID workflowId,
            @RequestParam(required = false) String description) {
        return Result.success(versionService.createVersion(
                workflowId,
                description,
                UUID.fromString(AppRequestContextHolder.requireUserId()),
                resolveUsername()));
    }

    @Operation(summary = "发布新版本")
    @PostMapping("/publish")
    public Result<WorkflowVersionDTO> publishVersion(
            @PathVariable UUID workflowId,
            @RequestParam(required = false) String description) {
        return Result.success(versionService.publishVersion(
                workflowId,
                description,
                UUID.fromString(AppRequestContextHolder.requireUserId()),
                resolveUsername()));
    }

    @Operation(summary = "获取工作流的所有版本")
    @GetMapping
    public Result<List<WorkflowVersionDTO>> getVersions(@PathVariable UUID workflowId) {
        return Result.success(versionService.getVersions(workflowId));
    }

    @Operation(summary = "获取指定版本")
    @GetMapping("/{versionNumber}")
    public Result<WorkflowVersionDTO> getVersion(
            @PathVariable UUID workflowId,
            @PathVariable Integer versionNumber) {
        return Result.success(versionService.getVersion(workflowId, versionNumber));
    }

    @Operation(summary = "回滚到指定版本")
    @PostMapping("/{versionNumber}/rollback")
    public Result<WorkflowVersionDTO> rollbackToVersion(
            @PathVariable UUID workflowId,
            @PathVariable Integer versionNumber) {
        return Result.success(versionService.rollbackToVersion(
                workflowId,
                versionNumber,
                UUID.fromString(AppRequestContextHolder.requireUserId()),
                resolveUsername()));
    }

    @Operation(summary = "删除版本")
    @DeleteMapping("/{versionId}")
    public Result<Void> deleteVersion(@PathVariable UUID versionId) {
        versionService.deleteVersion(versionId);
        return Result.success(null);
    }

    @Operation(summary = "获取当前版本")
    @GetMapping("/current")
    public Result<WorkflowVersionDTO> getCurrentVersion(@PathVariable UUID workflowId) {
        return Result.success(versionService.getCurrentVersion(workflowId));
    }

    @Operation(summary = "设置为当前版本")
    @PostMapping("/{versionId}/set-current")
    public Result<Void> setCurrentVersion(@PathVariable UUID versionId) {
        versionService.setCurrentVersion(versionId, UUID.fromString(AppRequestContextHolder.requireUserId()));
        return Result.success(null);
    }

    private String resolveUsername() {
        String username = AppRequestContextHolder.getUsername();
        return username != null && !username.isBlank() ? username : "Unknown";
    }
}
