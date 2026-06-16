package com.llmops.integration.controller;

import com.llmops.common.result.Result;
import com.llmops.common.web.auth.RequireRole;
import com.llmops.integration.dto.ComplianceDTO;
import com.llmops.integration.service.ComplianceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * 合规审计控制器
 */
@Slf4j
@RestController
@RequestMapping("/compliance")
@RequiredArgsConstructor
@Tag(name = "合规审计", description = "ISO 55001 合规审计、条款评估API")
public class ComplianceController {

    private final ComplianceService complianceService;

    // ==================== 条款 ====================

    @GetMapping("/clauses")
    @Operation(summary = "获取ISO 55001条款列表")
    public Result<List<ComplianceDTO.ClauseItem>> getClauses(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam(required = false) String category) {
        return Result.success(complianceService.getClauses(UUID.fromString(workspaceId), category));
    }

    // ==================== 审计 ====================

    @PostMapping("/audits")
    @Operation(summary = "创建合规审计")
    public Result<ComplianceDTO.AuditDetail> createAudit(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Name", required = false, defaultValue = "System") String userName,
            @RequestBody ComplianceDTO.CreateAuditRequest request) {
        return Result.success(complianceService.createAudit(
                UUID.fromString(workspaceId), UUID.fromString(userId), userName, request));
    }

    @GetMapping("/audits")
    @Operation(summary = "获取合规审计列表")
    public Result<List<ComplianceDTO.AuditSummary>> getAudits(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam(required = false) String status) {
        return Result.success(complianceService.getAudits(UUID.fromString(workspaceId), status));
    }

    @GetMapping("/audits/{auditId}")
    @Operation(summary = "获取合规审计详情")
    public Result<ComplianceDTO.AuditDetail> getAuditDetail(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable UUID auditId) {
        return Result.success(complianceService.getAuditDetail(UUID.fromString(workspaceId), auditId));
    }

    @PostMapping("/audits/{auditId}/start")
    @Operation(summary = "开始审计（为所有条款创建评估记录）")
    public Result<ComplianceDTO.AuditDetail> startAudit(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable UUID auditId) {
        return Result.success(complianceService.startAudit(UUID.fromString(workspaceId), auditId));
    }

    @PostMapping("/audits/{auditId}/assess")
    @Operation(summary = "评估单个条款")
    public Result<ComplianceDTO.AssessmentItem> assessClause(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Name", required = false, defaultValue = "System") String userName,
            @PathVariable UUID auditId,
            @RequestBody ComplianceDTO.AssessClauseRequest request) {
        return Result.success(complianceService.assessClause(
                UUID.fromString(workspaceId), auditId, UUID.fromString(userId), userName, request));
    }

    @PostMapping("/audits/{auditId}/complete")
    @Operation(summary = "完成审计")
    @RequireRole("admin")
    public Result<ComplianceDTO.AuditDetail> completeAudit(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable UUID auditId) {
        return Result.success(complianceService.completeAudit(UUID.fromString(workspaceId), auditId));
    }
}
