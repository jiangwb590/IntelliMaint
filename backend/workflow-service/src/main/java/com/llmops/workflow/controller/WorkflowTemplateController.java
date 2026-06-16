package com.llmops.workflow.controller;

import com.llmops.common.result.Result;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.workflow.dto.WorkflowTemplateDTO;
import com.llmops.workflow.service.WorkflowTemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * 工作流模板控制器
 */
@Tag(name = "工作流模板", description = "工作流模板市场相关接口")
@RestController
@RequestMapping("/workflow-templates")
@RequiredArgsConstructor
public class WorkflowTemplateController {

    private final WorkflowTemplateService templateService;

    @Operation(summary = "获取公开模板列表")
    @GetMapping
    public Result<Page<WorkflowTemplateDTO>> getPublicTemplates(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by("useCount").descending());
        return Result.success(templateService.getPublicTemplates(category, keyword, pageable));
    }

    @Operation(summary = "获取热门模板")
    @GetMapping("/hot")
    public Result<List<WorkflowTemplateDTO>> getHotTemplates(
            @RequestParam(defaultValue = "10") int limit) {
        return Result.success(templateService.getHotTemplates(limit));
    }

    @Operation(summary = "获取模板详情")
    @GetMapping("/{id}")
    public Result<WorkflowTemplateDTO> getTemplateDetail(@PathVariable UUID id) {
        return Result.success(templateService.getTemplateDetail(id));
    }

    @Operation(summary = "从模板创建工作流")
    @PostMapping("/{id}/create-workflow")
    public Result<UUID> createWorkflowFromTemplate(
            @PathVariable UUID id,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String workspaceId) {
        
        UUID wsId = workspaceId != null ? UUID.fromString(workspaceId) : AppRequestContextHolder.getWorkspaceId();
        UUID workflowId = templateService.createWorkflowFromTemplate(
                id, name, wsId, UUID.fromString(AppRequestContextHolder.requireUserId()));
        return Result.success(workflowId);
    }

    @Operation(summary = "从工作流创建模板")
    @PostMapping("/from-workflow/{workflowId}")
    public Result<WorkflowTemplateDTO> createTemplateFromWorkflow(
            @PathVariable UUID workflowId,
            @RequestParam String name,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String[] tags,
            @RequestParam(defaultValue = "true") Boolean isPublic) {
        
        return Result.success(templateService.createTemplateFromWorkflow(
                workflowId, name, description, category, tags, isPublic, 
                UUID.fromString(AppRequestContextHolder.requireUserId()), resolveUsername()));
    }

    @Operation(summary = "更新模板")
    @PutMapping("/{id}")
    public Result<WorkflowTemplateDTO> updateTemplate(
            @PathVariable UUID id,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String[] tags,
            @RequestParam(required = false) Boolean isPublic) {
        
        return Result.success(templateService.updateTemplate(
                id, name, description, category, tags, isPublic));
    }

    @Operation(summary = "删除模板")
    @DeleteMapping("/{id}")
    public Result<Void> deleteTemplate(@PathVariable UUID id) {
        templateService.deleteTemplate(id);
        return Result.success();
    }

    @Operation(summary = "点赞模板")
    @PostMapping("/{id}/like")
    public Result<Void> likeTemplate(@PathVariable UUID id) {
        templateService.likeTemplate(id);
        return Result.success();
    }

    @Operation(summary = "创建模板")
    @PostMapping
    public Result<WorkflowTemplateDTO> createTemplate(
            @RequestBody WorkflowTemplateDTO dto) {
        
        return Result.success(templateService.createTemplate(
                dto, UUID.fromString(AppRequestContextHolder.requireUserId()), resolveUsername()));
    }

    @Operation(summary = "获取所有分类")
    @GetMapping("/categories")
    public Result<List<String>> getAllCategories() {
        return Result.success(templateService.getAllCategories());
    }

    @Operation(summary = "获取用户创建的模板")
    @GetMapping("/user/{userId}")
    public Result<Page<WorkflowTemplateDTO>> getUserTemplates(
            @PathVariable UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return Result.success(templateService.getUserTemplates(userId, pageable));
    }

    private String resolveUsername() {
        String username = AppRequestContextHolder.getUsername();
        return username != null && !username.isBlank() ? username : "Unknown";
    }
}
