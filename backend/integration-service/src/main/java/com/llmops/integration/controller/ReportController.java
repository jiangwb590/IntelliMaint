package com.llmops.integration.controller;

import com.llmops.common.result.Result;
import com.llmops.common.web.auth.RequireRole;
import com.llmops.integration.dto.ReportDTO;
import com.llmops.integration.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * 报表引擎控制器
 */
@Slf4j
@RestController
@RequestMapping("/report")
@RequiredArgsConstructor
@Tag(name = "报表引擎", description = "报表模板、报表生成、调度管理API")
public class ReportController {

    private final ReportService reportService;

    // ==================== 模板管理 ====================

    @PostMapping("/templates")
    @Operation(summary = "创建报表模板")
    public Result<ReportDTO.TemplateDetail> createTemplate(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestBody ReportDTO.CreateTemplateRequest request) {
        return Result.success(reportService.createTemplate(UUID.fromString(workspaceId), request));
    }

    @GetMapping("/templates")
    @Operation(summary = "获取报表模板列表")
    public Result<List<ReportDTO.TemplateSummary>> getTemplates(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam(required = false) String category) {
        return Result.success(reportService.getTemplates(UUID.fromString(workspaceId), category));
    }

    @GetMapping("/templates/{templateId}")
    @Operation(summary = "获取报表模板详情")
    public Result<ReportDTO.TemplateDetail> getTemplateDetail(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable UUID templateId) {
        return Result.success(reportService.getTemplateDetail(UUID.fromString(workspaceId), templateId));
    }

    @PutMapping("/templates/{templateId}")
    @Operation(summary = "更新报表模板")
    public Result<ReportDTO.TemplateDetail> updateTemplate(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable UUID templateId,
            @RequestBody ReportDTO.UpdateTemplateRequest request) {
        return Result.success(reportService.updateTemplate(UUID.fromString(workspaceId), templateId, request));
    }

    @DeleteMapping("/templates/{templateId}")
    @Operation(summary = "删除报表模板")
    public Result<Void> deleteTemplate(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable UUID templateId) {
        reportService.deleteTemplate(UUID.fromString(workspaceId), templateId);
        return Result.success(null);
    }

    // ==================== 报表生成 ====================

    @PostMapping("/instances/generate")
    @Operation(summary = "生成报表")
    public Result<ReportDTO.InstanceDetail> generateReport(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Name", required = false, defaultValue = "System") String userName,
            @RequestBody ReportDTO.GenerateReportRequest request) {
        return Result.success(reportService.generateReport(
                UUID.fromString(workspaceId), UUID.fromString(userId), userName, request));
    }

    @GetMapping("/instances")
    @Operation(summary = "获取报表实例列表")
    public Result<List<ReportDTO.InstanceSummary>> getInstances(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam(required = false) UUID templateId,
            @RequestParam(required = false) String status) {
        return Result.success(reportService.getInstances(UUID.fromString(workspaceId), templateId, status));
    }

    @GetMapping("/instances/{instanceId}")
    @Operation(summary = "获取报表实例详情")
    public Result<ReportDTO.InstanceDetail> getInstanceDetail(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable UUID instanceId) {
        return Result.success(reportService.getInstanceDetail(UUID.fromString(workspaceId), instanceId));
    }

    @DeleteMapping("/instances/{instanceId}")
    @Operation(summary = "删除报表实例")
    public Result<Void> deleteInstance(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable UUID instanceId) {
        reportService.deleteInstance(UUID.fromString(workspaceId), instanceId);
        return Result.success(null);
    }

    // ==================== 调度管理 ====================

    @PostMapping("/schedules")
    @Operation(summary = "创建报表调度")
    public Result<ReportDTO.ScheduleSummary> createSchedule(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestBody ReportDTO.CreateScheduleRequest request) {
        return Result.success(reportService.createSchedule(UUID.fromString(workspaceId), request));
    }

    @GetMapping("/schedules")
    @Operation(summary = "获取报表调度列表")
    public Result<List<ReportDTO.ScheduleSummary>> getSchedules(
            @RequestHeader("X-Workspace-Id") String workspaceId) {
        return Result.success(reportService.getSchedules(UUID.fromString(workspaceId)));
    }

    @PutMapping("/schedules/{scheduleId}")
    @Operation(summary = "更新报表调度")
    public Result<ReportDTO.ScheduleSummary> updateSchedule(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable UUID scheduleId,
            @RequestBody ReportDTO.UpdateScheduleRequest request) {
        return Result.success(reportService.updateSchedule(UUID.fromString(workspaceId), scheduleId, request));
    }

    @DeleteMapping("/schedules/{scheduleId}")
    @Operation(summary = "删除报表调度")
    @RequireRole("admin")
    public Result<Void> deleteSchedule(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable UUID scheduleId) {
        reportService.deleteSchedule(UUID.fromString(workspaceId), scheduleId);
        return Result.success(null);
    }
}
