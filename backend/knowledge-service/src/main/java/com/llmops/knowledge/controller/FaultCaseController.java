package com.llmops.knowledge.controller;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.Result;
import com.llmops.common.result.ResultCode;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.knowledge.dto.*;
import com.llmops.knowledge.entity.FaultCase;
import com.llmops.knowledge.service.FaultCaseService;
import com.llmops.knowledge.service.CaseAnalysisService;
import com.llmops.knowledge.service.FaultWorkflowService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/fault-cases")
@RequiredArgsConstructor
public class FaultCaseController {

    private final FaultCaseService faultCaseService;
    private final CaseAnalysisService caseAnalysisService;
    private final FaultWorkflowService faultWorkflowService;

    @PostMapping
    public Result<FaultCaseDTO> create(@RequestBody FaultCaseCreateRequestDTO request) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(faultCaseService.create(workspaceId, AppRequestContextHolder.getUserId(), request));
    }

    @PostMapping("/trigger-event")
    public Result<FaultCaseDTO> triggerFromEvent(@RequestBody FaultCaseEventTriggerRequestDTO request) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(faultCaseService.triggerFromEvent(workspaceId, AppRequestContextHolder.getUserId(), request));
    }

    @GetMapping
    public Result<List<FaultCaseDTO>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) UUID equipmentId,
            @RequestParam(required = false) String equipmentName,
            @RequestParam(required = false) String equipmentCode,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startAt,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endAt
    ) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(faultCaseService.list(workspaceId, status, equipmentId, equipmentName, equipmentCode, startAt, endAt));
    }

    @GetMapping("/{id}")
    public Result<FaultCaseDTO> get(@PathVariable UUID id) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(faultCaseService.get(workspaceId, id));
    }

    @PostMapping("/{id}/diagnosis-result")
 public Result<Void> updateDiagnosisResult(
 @PathVariable UUID id,
 @RequestBody Map<String, Object> body
 ) {
 faultCaseService.updateDiagnosisResult(id, body);
 return Result.success(null);
 }

 @PostMapping("/{id}/transition")
    public Result<FaultCaseDTO> transition(@PathVariable UUID id, @RequestBody FaultCaseTransitionRequestDTO request) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(faultCaseService.transition(workspaceId, id, AppRequestContextHolder.getUserId(), request));
    }

    @PostMapping("/{id}/tasks")
    public Result<FaultTaskDTO> createTask(@PathVariable UUID id, @RequestBody FaultTaskCreateRequestDTO request) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(faultCaseService.createTask(workspaceId, id, AppRequestContextHolder.getUserId(), request));
    }

    @PostMapping("/{id}/sop-progress")
    public Result<FaultCaseDTO> updateSopProgress(@PathVariable UUID id, @RequestBody FaultCaseSopProgressRequestDTO request) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(faultCaseService.updateSopProgress(workspaceId, id, AppRequestContextHolder.getUserId(), request));
    }

    @PutMapping("/{id}/sop-progress")
    public Result<FaultCaseDTO> updateSopProgressPut(@PathVariable UUID id, @RequestBody FaultCaseSopProgressRequestDTO request) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(faultCaseService.updateSopProgress(workspaceId, id, AppRequestContextHolder.getUserId(), request));
    }

    @PostMapping("/{id}/sop-step/{stepIndex}/complete")
    public Result<FaultCaseDTO> completeSopStep(
            @PathVariable UUID id,
            @PathVariable int stepIndex,
            @RequestBody(required = false) Map<String, String> body) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        String remark = body != null ? body.get("remark") : null;
        return Result.success(faultCaseService.completeSopStep(workspaceId, id, stepIndex, AppRequestContextHolder.getUserId(), remark));
    }

    @GetMapping("/{id}/action-logs")
    public Result<List<FaultActionLogDTO>> actionLogs(@PathVariable UUID id) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(faultCaseService.listLogs(workspaceId, id));
    }

    @GetMapping("/metrics/roi")
    public Result<FaultCaseRoiMetricsDTO> roiMetrics(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startAt,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endAt
    ) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(faultCaseService.roiMetrics(workspaceId, startAt, endAt));
    }

    @GetMapping("/{id}/workflow-status")
    public Result<WorkflowExecutionResultDTO> getWorkflowStatus(@PathVariable UUID id) {
        AppRequestContextHolder.requireWorkspaceId();
        return Result.success(faultWorkflowService.getWorkflowStatus(id));
    }

    @GetMapping("/{id}/diagnosis-detail")
    public Result<Map<String, Object>> getDiagnosisDetail(@PathVariable UUID id) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        FaultCase faultCase = faultCaseService.getRawEntity(workspaceId, id);
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("id", faultCase.getId());
        detail.put("diagnosisConfidence", faultCase.getDiagnosisConfidence());
        detail.put("diagnosisExplanation", faultCase.getDiagnosisExplanation());
        detail.put("agentCallChain", faultCase.getAgentCallChain());
        return Result.success(detail);
    }

    @PostMapping("/{id}/review")
    public Result<Void> submitReview(@PathVariable UUID id, @RequestBody FaultCaseReviewDTO review) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        faultCaseService.submitReview(workspaceId, id, AppRequestContextHolder.getUserId(), review);
        return Result.success(null);
    }

    @GetMapping("/analysis/similar")
    public Result<Map<String, Object>> analyzeSimilarCases(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startAt,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endAt
    ) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(caseAnalysisService.analyzeSimilarCases(workspaceId, startAt, endAt));
    }

    @PostMapping("/{id}/rate-diagnosis")
    public Result<Void> rateDiagnosis(@PathVariable UUID id, @RequestBody DiagnosisRatingRequestDTO request) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        if (request.getRating() == null || request.getRating() < 1 || request.getRating() > 5) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "rating must be between 1 and 5");
        }
        faultCaseService.rateDiagnosis(workspaceId, id, AppRequestContextHolder.getUserId(), request.getRating(), request.getComment());
        return Result.success(null);
    }
}
