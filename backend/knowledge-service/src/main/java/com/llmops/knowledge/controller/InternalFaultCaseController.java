package com.llmops.knowledge.controller;

import com.llmops.common.result.Result;
import com.llmops.knowledge.entity.FaultCase;
import com.llmops.knowledge.service.FaultCaseService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 故障案例内部 API 控制器
 * 用于服务间调用，无需 Gateway 转发
 */
@RestController
@RequestMapping("/api/v1/internal/fault-cases")
@RequiredArgsConstructor
public class InternalFaultCaseController {

    private final FaultCaseService faultCaseService;

    /**
     * 获取故障案例详情（供其他服务调用）
     */
    @GetMapping("/{id}")
    public Result<Map<String, Object>> getFaultCase(
            @PathVariable UUID id,
            @RequestHeader("X-Workspace-Id") UUID workspaceId) {
        try {
            FaultCase faultCase = faultCaseService.getRawEntity(workspaceId, id);
            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("id", faultCase.getId());
            detail.put("workspaceId", faultCase.getWorkspaceId());
            detail.put("equipmentId", faultCase.getEquipmentId());
            detail.put("title", faultCase.getTitle());
            detail.put("description", faultCase.getDescription());
            detail.put("status", faultCase.getStatus());
            detail.put("riskLevel", faultCase.getRiskLevel());
            detail.put("sopProgress", faultCase.getSopProgress());
            detail.put("sopSteps", faultCase.getSopSteps());
            detail.put("recommendedParts", faultCase.getRecommendedParts());
            detail.put("citations", faultCase.getCitations());
            detail.put("diagnosisConfidence", faultCase.getDiagnosisConfidence());
            detail.put("diagnosisExplanation", faultCase.getDiagnosisExplanation());
            detail.put("workOrderId", faultCase.getWorkOrderId());
            return Result.success(detail);
        } catch (IllegalArgumentException e) {
            return Result.error(e.getMessage());
        }
    }

    /**
     * 更新故障案例关联的工单ID
     */
    @PostMapping("/{id}/work-order")
    public Result<Void> updateWorkOrderId(
            @PathVariable UUID id,
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestHeader("X-User-Id") String operatorId,
            @RequestBody Map<String, Object> request) {
        try {
            UUID workOrderId = request.get("workOrderId") != null 
                    ? UUID.fromString(request.get("workOrderId").toString()) 
                    : null;
            faultCaseService.updateWorkOrderId(workspaceId, id, workOrderId, operatorId);
            return Result.success(null);
        } catch (IllegalArgumentException e) {
            return Result.error(e.getMessage());
        }
    }

    /**
     * 工单完成时更新故障案例状态
     */
    @PostMapping("/{id}/complete")
    public Result<Void> onWorkOrderCompleted(
            @PathVariable UUID id,
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestHeader("X-User-Id") String operatorId) {
        try {
            faultCaseService.onWorkOrderCompleted(workspaceId, id, operatorId);
            return Result.success(null);
        } catch (IllegalArgumentException e) {
            return Result.error(e.getMessage());
        }
    }
}
