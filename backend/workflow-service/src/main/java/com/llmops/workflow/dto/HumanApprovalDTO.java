package com.llmops.workflow.dto;

import com.llmops.workflow.entity.HumanApproval;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * 人工审批 DTO
 */
@Data
public class HumanApprovalDTO {

    private UUID id;

    private UUID executionId;

    private UUID workflowId;

    private String nodeId;

    private String nodeName;

    /**
     * 审批类型：approval-审批确认，form-表单填写，choice-选择分支
     */
    private String approvalType;

    /**
     * 审批状态：pending-待处理，approved-已通过，rejected-已拒绝，edited-已编辑
     */
    private String status;

    private String title;

    private String description;

    /**
     * 待审批的数据
     */
    private Map<String, Object> pendingData;

    /**
     * 审批结果数据
     */
    private Map<String, Object> resultData;

    private String comment;

    private UUID approverId;

    private String approverName;

    private LocalDateTime approvedAt;

    private Integer timeoutMinutes;

    private String timeoutAction;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    /**
     * 审批决策类型：APPROVE-全部通过, PARTIAL-部分通过, REQUEST_INFO-需补充信息, REJECT-拒绝
     */
    private String decision;

    /**
     * 已通过的步骤（JSON数组字符串，如 "[1,2,3]"）
     */
    private String approvedSteps;

    /**
     * 需现场确认的步骤（JSON数组字符串）
     */
    private String flaggedSteps;

    /**
     * 审批意见/补充要求
     */
    private String approvalComment;

    /**
     * 从实体转换
     */
    public static HumanApprovalDTO fromEntity(HumanApproval entity) {
        if (entity == null) {
            return null;
        }
        HumanApprovalDTO dto = new HumanApprovalDTO();
        dto.setId(entity.getId());
        dto.setExecutionId(entity.getExecutionId());
        dto.setWorkflowId(entity.getWorkflowId());
        dto.setNodeId(entity.getNodeId());
        dto.setNodeName(entity.getNodeName());
        dto.setApprovalType(entity.getApprovalType());
        dto.setStatus(entity.getStatus());
        dto.setTitle(entity.getTitle());
        dto.setDescription(entity.getDescription());
        dto.setComment(entity.getComment());
        dto.setApproverId(entity.getApproverId());
        dto.setApproverName(entity.getApproverName());
        dto.setApprovedAt(entity.getApprovedAt());
        dto.setTimeoutMinutes(entity.getTimeoutMinutes());
        dto.setTimeoutAction(entity.getTimeoutAction());
        dto.setCreatedAt(entity.getCreatedAt());
        dto.setUpdatedAt(entity.getUpdatedAt());
        dto.setDecision(entity.getDecision());
        dto.setApprovedSteps(entity.getApprovedSteps());
        dto.setFlaggedSteps(entity.getFlaggedSteps());
        dto.setApprovalComment(entity.getApprovalComment());
        return dto;
    }
}
