package com.llmops.workflow.controller;

import com.llmops.common.exception.BusinessException;
import com.llmops.workflow.dto.HumanApprovalDTO;
import com.llmops.common.result.ResultCode;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.workflow.entity.HumanApproval;
import com.llmops.workflow.service.HumanApprovalService;
import com.llmops.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 人工审批控制器
 */
@Slf4j
@RestController
@RequestMapping("/human-approvals")
@RequiredArgsConstructor
@Tag(name = "人工审批", description = "工作流人工审批相关接口")
public class HumanApprovalController {

    private final HumanApprovalService approvalService;

    @GetMapping("/pending")
    @Operation(summary = "获取待处理审批列表")
    public Result<Page<HumanApprovalDTO>> getPendingApprovals(
            @Parameter(description = "页码") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "20") int size) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<HumanApproval> approvals = approvalService.getPendingApprovals(pageRequest);
        Page<HumanApprovalDTO> dtoPage = approvals.map(this::toDTO);
        return Result.success(dtoPage);
    }

    @GetMapping("/pending/user/{userId}")
    @Operation(summary = "获取用户的待处理审批")
    public Result<List<HumanApprovalDTO>> getPendingApprovalsForUser(
            @Parameter(description = "用户ID") @PathVariable UUID userId) {
        List<HumanApproval> approvals = approvalService.getPendingApprovalsForUser(userId);
        List<HumanApprovalDTO> dtoList = approvals.stream().map(this::toDTO).collect(Collectors.toList());
        return Result.success(dtoList);
    }

    @GetMapping("/{approvalId}")
    @Operation(summary = "获取审批详情")
    public Result<HumanApprovalDTO> getApproval(
            @Parameter(description = "审批ID") @PathVariable UUID approvalId) {
        HumanApproval approval = approvalService.getApproval(approvalId);
        if (approval == null) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "审批记录不存在");
        }
        return Result.success(toDTO(approval));
    }

    @GetMapping("/execution/{executionId}")
    @Operation(summary = "获取执行中的待处理审批")
    public Result<HumanApprovalDTO> getPendingApprovalByExecution(
            @Parameter(description = "执行ID") @PathVariable UUID executionId) {
        HumanApproval approval = approvalService.getPendingApprovalByExecution(executionId);
        if (approval == null) {
            return Result.success(null);
        }
        return Result.success(toDTO(approval));
    }

    @GetMapping("/history/{executionId}")
    @Operation(summary = "获取审批历史")
    public Result<List<HumanApprovalDTO>> getApprovalHistory(
            @Parameter(description = "执行ID") @PathVariable UUID executionId) {
        List<HumanApproval> approvals = approvalService.getApprovalHistory(executionId);
        List<HumanApprovalDTO> dtoList = approvals.stream().map(this::toDTO).collect(Collectors.toList());
        return Result.success(dtoList);
    }

    @PostMapping("/{approvalId}/approve")
    @Operation(summary = "审批通过")
    public Result<HumanApprovalDTO> approve(
            @Parameter(description = "审批ID") @PathVariable UUID approvalId,
            @RequestBody ApprovalRequest request) {
        try {
            HumanApproval approval = approvalService.approve(
                    approvalId,
                    UUID.fromString(AppRequestContextHolder.requireUserId()),
                    resolveApproverName(),
                    request.getComment(),
                    request.getModifiedData()
            );
            return Result.success(toDTO(approval));
        } catch (Exception e) {
            log.error("审批通过失败: approvalId={}", approvalId, e);
            throw new BusinessException(ResultCode.ERROR, e.getMessage());
        }
    }

    @PostMapping("/{approvalId}/reject")
    @Operation(summary = "审批拒绝")
    public Result<HumanApprovalDTO> reject(
            @Parameter(description = "审批ID") @PathVariable UUID approvalId,
            @RequestBody ApprovalRequest request) {
        try {
            HumanApproval approval = approvalService.reject(
                    approvalId,
                    UUID.fromString(AppRequestContextHolder.requireUserId()),
                    resolveApproverName(),
                    request.getComment()
            );
            return Result.success(toDTO(approval));
        } catch (Exception e) {
            log.error("审批拒绝失败: approvalId={}", approvalId, e);
            throw new BusinessException(ResultCode.ERROR, e.getMessage());
        }
    }

    @PostMapping("/{approvalId}/edit")
    @Operation(summary = "编辑数据后继续")
    public Result<HumanApprovalDTO> edit(
            @Parameter(description = "审批ID") @PathVariable UUID approvalId,
            @RequestBody EditRequest request) {
        try {
            HumanApproval approval = approvalService.edit(
                    approvalId,
                    UUID.fromString(AppRequestContextHolder.requireUserId()),
                    resolveApproverName(),
                    request.getEditedData(),
                    request.getComment()
            );
            return Result.success(toDTO(approval));
        } catch (Exception e) {
            log.error("编辑数据失败: approvalId={}", approvalId, e);
            throw new BusinessException(ResultCode.ERROR, e.getMessage());
        }
    }

    @GetMapping("/count/pending")
    @Operation(summary = "统计待处理审批数量")
    public Result<Long> countPendingApprovals() {
        long count = approvalService.countPendingApprovals();
        return Result.success(count);
    }

    /**
     * 转换实体为 DTO
     */
    private HumanApprovalDTO toDTO(HumanApproval approval) {
        HumanApprovalDTO dto = HumanApprovalDTO.fromEntity(approval);
        // 解析 JSON 字段
        if (approval.getPendingData() != null) {
            dto.setPendingData(parseJson(approval.getPendingData()));
        }
        if (approval.getResultData() != null) {
            dto.setResultData(parseJson(approval.getResultData()));
        }
        return dto;
    }

    /**
     * 解析 JSON 字符串
     */
    private Map<String, Object> parseJson(String json) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper()
                    .readValue(json, new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return null;
        }
    }

    private String resolveApproverName() {
        String username = AppRequestContextHolder.getUsername();
        return username != null && !username.isBlank() ? username : "Unknown";
    }

    /**
     * 审批请求
     */
    @lombok.Data
    public static class ApprovalRequest {
        private String comment;
        private Map<String, Object> modifiedData;
    }

    /**
     * 编辑请求
     */
    @lombok.Data
    public static class EditRequest {
        private Map<String, Object> editedData;
        private String comment;
    }
}
