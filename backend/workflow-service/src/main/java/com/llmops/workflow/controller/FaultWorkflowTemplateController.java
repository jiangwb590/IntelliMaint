package com.llmops.workflow.controller;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.Result;
import com.llmops.common.result.ResultCode;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.workflow.dto.CreateWorkflowRequest;
import com.llmops.workflow.dto.WorkflowDTO;
import com.llmops.workflow.dto.WorkflowExecutionDTO;
import com.llmops.workflow.dto.WorkflowTemplateDTO;
import com.llmops.workflow.service.WorkflowService;
import com.llmops.workflow.service.WorkflowTemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 故障工作流模板管理控制器
 */
@Slf4j
@Tag(name = "故障工作流模板", description = "故障处理工作流模板 CRUD 接口")
@RestController
@RequestMapping("/fault-workflow-templates")
@RequiredArgsConstructor
public class FaultWorkflowTemplateController {

    private final WorkflowTemplateService templateService;
    private final WorkflowService workflowService;

    @Operation(summary = "按故障条件查询模板列表")
    @GetMapping
    public Result<List<WorkflowTemplateDTO>> getFaultTemplates(
            @RequestParam(required = false) String faultType,
            @RequestParam(required = false) String severity) {

        return Result.success(templateService.getFaultTemplates(
                AppRequestContextHolder.requireWorkspaceId(), faultType, severity));
    }

    @Operation(summary = "匹配故障工作流模板",
               description = "根据 faultType + severity 匹配最合适的模板，供 knowledge-service 触发工作流使用")
    @PostMapping("/match")
    public Result<Map<String, Object>> matchTemplate(
            @RequestBody Map<String, Object> request) {

        String faultType = (String) request.get("faultType");
        String severity   = (String) request.get("severity");
        UUID workspaceId = AppRequestContextHolder.getWorkspaceId();
        if (workspaceId == null && request.get("workspaceId") instanceof String requestWorkspaceId) {
            workspaceId = UUID.fromString(requestWorkspaceId);
        }

        if (workspaceId == null || faultType == null) {
            throw new BusinessException(ResultCode.PARAM_MISSING, "workspaceId 和 faultType 不能为空");
        }

        List<WorkflowTemplateDTO> templates = templateService.getFaultTemplates(
                workspaceId, faultType, severity);

        if (templates.isEmpty()) {
            // 尝试不限 severity 再查一次
            templates = templateService.getFaultTemplates(workspaceId, faultType, null);
        }

        if (templates.isEmpty()) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "未找到匹配的故障工作流模板: faultType=" + faultType);
        }

        // 取第一个匹配的模板
        WorkflowTemplateDTO tpl = templates.get(0);
        Map<String, Object> result = new HashMap<>();
        result.put("id",          tpl.getId() != null ? tpl.getId().toString() : null);
        result.put("name",        tpl.getName());
        result.put("autoTrigger", tpl.getAutoTrigger());
        result.put("faultType",   tpl.getFaultType());
        result.put("severity",    tpl.getSeverity());
        return Result.success(result);
    }

    @Operation(summary = "触发故障工作流执行",
               description = "根据模板 ID 创建工作流实例并立即执行，返回 executionId")
    @PostMapping("/execute")
    public Result<Map<String, Object>> executeByTemplate(
            @RequestBody Map<String, Object> request) {

        String templateId = (String) request.get("templateId");
        UUID workspaceId = AppRequestContextHolder.getWorkspaceId();
        if (workspaceId == null && request.get("workspaceId") instanceof String requestWorkspaceId) {
            workspaceId = UUID.fromString(requestWorkspaceId);
        }

        if (templateId == null) {
            throw new BusinessException(ResultCode.PARAM_MISSING, "templateId 不能为空");
        }
        if (workspaceId == null) {
            throw new BusinessException(ResultCode.PARAM_MISSING, "workspaceId 不能为空");
        }

        try {
            // 1. 获取模板详情
            WorkflowTemplateDTO template = templateService.getTemplateDetail(UUID.fromString(templateId));
            if (template == null || template.getDefinition() == null) {
                throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "模板不存在或无有效定义: " + templateId);
            }

            // 2. 根据模板创建临时工作流实例
            CreateWorkflowRequest createReq = new CreateWorkflowRequest();
            createReq.setName(template.getName() + "-执行实例-" + System.currentTimeMillis());
            createReq.setDescription("从故障模板自动创建: " + template.getName());
            createReq.setWorkspaceId(workspaceId.toString());
            createReq.setDefinition(template.getDefinition());

            WorkflowDTO workflow = workflowService.createWorkflow(createReq, UUID.fromString(AppRequestContextHolder.requireUserId()));

            // 3. 立即执行工作流
            @SuppressWarnings("unchecked")
            Map<String, Object> variables = request.containsKey("variables")
                    ? (Map<String, Object>) request.get("variables")
                    : new HashMap<>();

            variables.putIfAbsent("workspaceId", workspaceId.toString());

            WorkflowExecutionDTO execution = workflowService.executeWorkflow(
                    workflow.getId(), variables, UUID.fromString(AppRequestContextHolder.requireUserId()));

            Map<String, Object> result = new HashMap<>();
            result.put("executionId", execution.getId() != null ? execution.getId().toString() : null);
            result.put("workflowId",   workflow.getId() != null ? workflow.getId().toString() : null);
            result.put("status",       execution.getStatus());
            return Result.success(result);

        } catch (Exception e) {
            log.error("触发故障工作流执行失败: templateId={}, error={}", templateId, e.getMessage(), e);
            throw new BusinessException(ResultCode.ERROR, "工作流执行失败: " + e.getMessage());
        }
    }

    @Operation(summary = "创建故障工作流模板")
    @PostMapping
    public Result<WorkflowTemplateDTO> createFaultTemplate(
            @RequestBody WorkflowTemplateDTO dto) {

        return Result.success(templateService.createFaultTemplate(
                dto,
                AppRequestContextHolder.requireWorkspaceId(),
                UUID.fromString(AppRequestContextHolder.requireUserId()),
                resolveUsername()));
    }

    @Operation(summary = "更新故障工作流模板（version 自动 +1）")
    @PutMapping("/{id}")
    public Result<WorkflowTemplateDTO> updateFaultTemplate(
            @PathVariable UUID id,
            @RequestBody WorkflowTemplateDTO dto) {

        return Result.success(templateService.updateFaultTemplate(id, dto));
    }

    @Operation(summary = "软删除故障工作流模板（enabled=false）")
    @DeleteMapping("/{id}")
    public Result<Void> deleteFaultTemplate(@PathVariable UUID id) {
        templateService.disableTemplate(id);
        return Result.success();
    }

    private String resolveUsername() {
        String username = AppRequestContextHolder.getUsername();
        return username != null && !username.isBlank() ? username : "Unknown";
    }
}
