package com.llmops.workflow.controller;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.Result;
import com.llmops.common.result.ResultCode;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.workflow.dto.*;
import com.llmops.workflow.engine.WorkflowEngine;
import com.llmops.workflow.entity.Workflow;
import com.llmops.workflow.entity.WorkflowExecution;
import com.llmops.workflow.service.DslExportService;
import com.llmops.workflow.service.DslImportService;
import com.llmops.workflow.service.WorkflowRollbackService;
import com.llmops.workflow.service.WorkflowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 工作流控制器
 */
@Tag(name = "工作流管理", description = "工作流的创建、编辑、发布和执行")
@RestController
@RequestMapping("/workflows")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class WorkflowController {

    private final WorkflowService workflowService;
    private final DslExportService dslExportService;
    private final DslImportService dslImportService;
    private final WorkflowEngine workflowEngine;
    private final WorkflowRollbackService workflowRollbackService;

    @Operation(summary = "创建工作流")
    @PostMapping
    public Result<WorkflowDTO> createWorkflow(@Valid @RequestBody CreateWorkflowRequest request) {
        UUID userId = UUID.fromString(AppRequestContextHolder.requireUserId());
        if (request.getWorkspaceId() == null || request.getWorkspaceId().isBlank()) {
            UUID workspaceId = AppRequestContextHolder.getWorkspaceId();
            if (workspaceId != null) {
                request.setWorkspaceId(workspaceId.toString());
            }
        }
        return Result.success(workflowService.createWorkflow(request, userId));
    }

    @Operation(summary = "更新工作流")
    @PutMapping("/{id}")
    public Result<WorkflowDTO> updateWorkflow(
            @PathVariable String id,
            @Valid @RequestBody UpdateWorkflowRequest request) {
        UUID userId = UUID.fromString(AppRequestContextHolder.requireUserId());
        return Result.success(workflowService.updateWorkflow(UUID.fromString(id), request, userId));
    }

    @Operation(summary = "删除工作流")
    @DeleteMapping("/{id}")
    public Result<Void> deleteWorkflow(@PathVariable String id) {
        workflowService.deleteWorkflow(UUID.fromString(id));
        return Result.success();
    }

    @Operation(summary = "获取工作流详情")
    @GetMapping("/{id}")
    public Result<WorkflowDTO> getWorkflow(@PathVariable String id) {
        return Result.success(workflowService.getWorkflow(UUID.fromString(id)));
    }

    @Operation(summary = "获取工作流列表")
    @GetMapping
    public Result<Page<WorkflowDTO>> listWorkflows(
            @RequestParam(required = false) String workspaceId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by("updatedAt").descending());
        UUID wsId = workspaceId != null ? UUID.fromString(workspaceId) : AppRequestContextHolder.getWorkspaceId();
        return Result.success(workflowService.listWorkflows(wsId, status, keyword, pageable));
    }

    @Operation(summary = "更新工作流定义")
    @PutMapping("/{id}/definition")
    public Result<WorkflowDTO> updateWorkflowDefinition(
            @PathVariable String id,
            @RequestBody WorkflowDefinition definition) {
        UUID userId = UUID.fromString(AppRequestContextHolder.requireUserId());
        return Result.success(workflowService.updateWorkflowDefinition(UUID.fromString(id), definition, userId));
    }

    @Operation(summary = "发布工作流")
    @PostMapping("/{id}/publish")
    public Result<WorkflowDTO> publishWorkflow(@PathVariable String id) {
        UUID userId = UUID.fromString(AppRequestContextHolder.requireUserId());
        return Result.success(workflowService.publishWorkflow(UUID.fromString(id), userId));
    }

    @Operation(summary = "取消发布工作流")
    @PostMapping("/{id}/unpublish")
    public Result<WorkflowDTO> unpublishWorkflow(@PathVariable String id) {
        UUID userId = UUID.fromString(AppRequestContextHolder.requireUserId());
        return Result.success(workflowService.unpublishWorkflow(UUID.fromString(id), userId));
    }

    @Operation(summary = "执行工作流")
    @PostMapping("/{id}/execute")
    public Result<WorkflowExecutionDTO> executeWorkflow(
            @PathVariable String id,
            @RequestBody Map<String, Object> inputs) {
        UUID userId = UUID.fromString(AppRequestContextHolder.requireUserId());
        // 把 workspaceId 注入到执行上下文，供各节点使用
        Map<String, Object> enrichedInputs = new java.util.HashMap<>(inputs);
        UUID workspaceId = AppRequestContextHolder.getWorkspaceId();
        if (workspaceId != null) {
            enrichedInputs.putIfAbsent("workspaceId", workspaceId.toString());
        }
        return Result.success(workflowService.executeWorkflow(UUID.fromString(id), enrichedInputs, userId));
    }

    @Operation(summary = "获取工作流执行记录")
    @GetMapping("/{id}/executions")
    public Result<Page<WorkflowExecutionDTO>> listWorkflowExecutions(
            @PathVariable String id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by("startedAt").descending());
        return Result.success(workflowService.listWorkflowExecutions(UUID.fromString(id), pageable));
    }

    @Operation(summary = "获取执行详情")
    @GetMapping("/executions/{executionId}")
    public Result<WorkflowExecutionDTO> getExecutionDetail(@PathVariable String executionId) {
        return Result.success(workflowService.getExecutionDetail(UUID.fromString(executionId)));
    }

    @Operation(summary = "导出工作流为 DSL")
    @GetMapping("/{id}/export")
    public ResponseEntity<String> exportWorkflowDsl(@PathVariable String id) {
        String dsl = dslExportService.exportToDsl(UUID.fromString(id));
        
        // 获取工作流名称用于文件名
        WorkflowDTO workflow = workflowService.getWorkflow(UUID.fromString(id));
        String filename = workflow.getName() + ".json";
        
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_JSON)
                .body(dsl);
    }

    @Operation(summary = "导入工作流 DSL")
    @PostMapping("/import")
    public Result<WorkflowDTO> importWorkflowDsl(
            @RequestBody String dslJson,
            @RequestParam(required = false) String name) {
        UUID userId = UUID.fromString(AppRequestContextHolder.requireUserId());
        return Result.success(dslImportService.importFromDsl(dslJson, userId, name));
    }

    @Operation(summary = "验证 DSL 格式")
    @PostMapping("/validate-dsl")
    public Result<Map<String, Object>> validateDsl(@RequestBody String dslJson) {
        boolean valid = dslImportService.isValidDsl(dslJson);
        Map<String, Object> result = new java.util.HashMap<>();
        result.put("valid", valid);
        
        if (valid) {
            result.put("name", dslImportService.getWorkflowNameFromDsl(dslJson));
            result.put("description", dslImportService.getWorkflowDescriptionFromDsl(dslJson));
        }
        
        return Result.success(result);
    }

    @Operation(summary = "获取执行日志")
    @GetMapping("/executions/{executionId}/logs")
    public Result<List<WorkflowExecutionLogDTO>> getExecutionLogs(@PathVariable String executionId) {
        return Result.success(workflowService.getExecutionLogs(UUID.fromString(executionId)));
    }

    @Operation(summary = "获取节点执行日志")
    @GetMapping("/executions/{executionId}/nodes/{nodeId}/logs")
    public Result<List<WorkflowExecutionLogDTO>> getNodeExecutionLogs(
            @PathVariable String executionId,
            @PathVariable String nodeId) {
        return Result.success(workflowService.getNodeExecutionLogs(UUID.fromString(executionId), nodeId));
    }

    @Operation(summary = "恢复工作流执行（人工审批后）")
    @PostMapping("/executions/{executionId}/resume")
    public Result<WorkflowExecutionDTO> resumeExecution(@PathVariable String executionId) {
        WorkflowExecution execution = workflowEngine.resume(UUID.fromString(executionId));
        return Result.success(workflowService.getExecutionDetail(execution.getId()));
    }

    @Operation(summary = "检查执行实例是否可以软回滚")
    @GetMapping("/executions/{executionId}/can-rollback")
    public Result<Boolean> canRollback(@PathVariable String executionId) {
        boolean canRollback = workflowRollbackService.canRollback(UUID.fromString(executionId));
        return Result.success(canRollback);
    }

    @Operation(summary = "执行软回滚")
    @PostMapping("/executions/{executionId}/rollback")
    public Result<Void> softRollback(
            @PathVariable String executionId,
            @RequestBody RollbackRequest request) {
        try {
            workflowRollbackService.softRollback(UUID.fromString(executionId), request.getRollbackToNode());
            return Result.success();
        } catch (Exception e) {
            throw new BusinessException(ResultCode.ERROR, e.getMessage());
        }
    }

    /**
     * 软回滚请求体
     */
    @lombok.Data
    public static class RollbackRequest {
        private String rollbackToNode;
    }
}
