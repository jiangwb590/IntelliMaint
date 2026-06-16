package com.llmops.workflow.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.workflow.dto.HumanApprovalDTO;
import com.llmops.workflow.engine.WorkflowEngine;
import com.llmops.workflow.entity.HumanApproval;
import com.llmops.workflow.entity.WorkflowExecution;
import com.llmops.workflow.repository.HumanApprovalRepository;
import com.llmops.workflow.repository.WorkflowExecutionRepository;
import com.llmops.workflow.service.HumanApprovalService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 人工审批服务实现
 */
@Slf4j
@Service
public class HumanApprovalServiceImpl implements HumanApprovalService {

    private final HumanApprovalRepository approvalRepository;
    private final WorkflowExecutionRepository executionRepository;
    private final WorkflowEngine workflowEngine;
    private final ObjectMapper objectMapper;

    public HumanApprovalServiceImpl(
            HumanApprovalRepository approvalRepository,
            WorkflowExecutionRepository executionRepository,
            @Lazy WorkflowEngine workflowEngine,
            ObjectMapper objectMapper) {
        this.approvalRepository = approvalRepository;
        this.executionRepository = executionRepository;
        this.workflowEngine = workflowEngine;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public HumanApproval createApproval(HumanApprovalDTO dto) {
        HumanApproval approval = new HumanApproval();
        approval.setExecutionId(dto.getExecutionId());
        approval.setWorkflowId(dto.getWorkflowId());
        approval.setNodeId(dto.getNodeId());
        approval.setNodeName(dto.getNodeName());
        approval.setApprovalType(dto.getApprovalType() != null ? dto.getApprovalType() : "approval");
        approval.setStatus("pending");
        approval.setTitle(dto.getTitle());
        approval.setDescription(dto.getDescription());
        approval.setTimeoutMinutes(dto.getTimeoutMinutes());
        approval.setTimeoutAction(dto.getTimeoutAction());

        if (dto.getPendingData() != null) {
            try {
                approval.setPendingData(objectMapper.writeValueAsString(dto.getPendingData()));
            } catch (JsonProcessingException e) {
                log.error("序列化待审批数据失败", e);
            }
        }

        return approvalRepository.save(approval);
    }

    @Override
    public HumanApproval getApproval(UUID approvalId) {
        return approvalRepository.findById(approvalId).orElse(null);
    }

    @Override
    public HumanApproval getPendingApprovalByExecution(UUID executionId) {
        return approvalRepository.findByExecutionIdAndStatus(executionId, "pending").orElse(null);
    }

    @Override
    public HumanApproval getApprovalByExecutionAndNode(UUID executionId, String nodeId) {
        return approvalRepository.findByExecutionIdAndNodeId(executionId, nodeId).orElse(null);
    }

    @Override
    public List<HumanApproval> getPendingApprovalsForUser(UUID userId) {
        return approvalRepository.findPendingApprovalsForUser(userId);
    }

    @Override
    public Page<HumanApproval> getPendingApprovals(Pageable pageable) {
        return approvalRepository.findByStatus("pending", pageable);
    }

    @Override
    @Transactional
    public HumanApproval approve(UUID approvalId, UUID approverId, String approverName, String comment, Map<String, Object> modifiedData) {
        HumanApproval approval = approvalRepository.findById(approvalId)
                .orElseThrow(() -> new RuntimeException("审批记录不存在"));

        if (!"pending".equals(approval.getStatus())) {
            throw new RuntimeException("审批记录状态异常，无法审批");
        }

        // 从 modifiedData 中提取部分批准扩展字段
        String decision = modifiedData != null ? (String) modifiedData.get("decision") : null;
        String approvedSteps = null;
        String flaggedSteps = null;
        String approvalComment = modifiedData != null ? (String) modifiedData.get("approvalComment") : null;

        if (modifiedData != null) {
            Object approvedStepsObj = modifiedData.get("approvedSteps");
            if (approvedStepsObj != null) {
                try {
                    approvedSteps = objectMapper.writeValueAsString(approvedStepsObj);
                } catch (JsonProcessingException e) {
                    log.warn("序列化 approvedSteps 失败", e);
                }
            }
            Object flaggedStepsObj = modifiedData.get("flaggedSteps");
            if (flaggedStepsObj != null) {
                try {
                    flaggedSteps = objectMapper.writeValueAsString(flaggedStepsObj);
                } catch (JsonProcessingException e) {
                    log.warn("序列化 flaggedSteps 失败", e);
                }
            }
        }

        // 决定最终状态：PARTIAL 对应 "partial"，其余视为 "approved"
        String finalStatus = "PARTIAL".equalsIgnoreCase(decision) ? "partial" : "approved";

        approval.setStatus(finalStatus);
        approval.setApproverId(approverId);
        approval.setApproverName(approverName);
        approval.setComment(comment);
        approval.setApprovedAt(LocalDateTime.now());
        approval.setDecision(decision != null ? decision.toUpperCase() : "APPROVE");
        approval.setApprovedSteps(approvedSteps);
        approval.setFlaggedSteps(flaggedSteps);
        approval.setApprovalComment(approvalComment);

        if (modifiedData != null) {
            try {
                approval.setResultData(objectMapper.writeValueAsString(modifiedData));
            } catch (JsonProcessingException e) {
                log.error("序列化审批结果数据失败", e);
            }
        }

        approval = approvalRepository.save(approval);

        // 审批通过后，恢复工作流执行
        try {
            log.info("审批通过，恢复工作流执行: executionId={}, decision={}", approval.getExecutionId(), decision);
            workflowEngine.resume(approval.getExecutionId());
        } catch (Exception e) {
            log.error("恢复工作流执行失败: executionId={}", approval.getExecutionId(), e);
        }

        return approval;
    }

    @Override
    @Transactional
    public HumanApproval reject(UUID approvalId, UUID approverId, String approverName, String comment) {
        HumanApproval approval = approvalRepository.findById(approvalId)
                .orElseThrow(() -> new RuntimeException("审批记录不存在"));

        if (!"pending".equals(approval.getStatus())) {
            throw new RuntimeException("审批记录状态异常，无法拒绝");
        }

        approval.setStatus("rejected");
        approval.setApproverId(approverId);
        approval.setApproverName(approverName);
        approval.setComment(comment);
        approval.setApprovedAt(LocalDateTime.now());

        approval = approvalRepository.save(approval);
        
        // 拒绝后，恢复工作流执行（工作流引擎会检测到拒绝状态并终止）
        try {
            log.info("审批拒绝，恢复工作流执行: executionId={}", approval.getExecutionId());
            workflowEngine.resume(approval.getExecutionId());
        } catch (Exception e) {
            log.error("恢复工作流执行失败: executionId={}", approval.getExecutionId(), e);
        }

        return approval;
    }

    @Override
    @Transactional
    public HumanApproval edit(UUID approvalId, UUID approverId, String approverName, Map<String, Object> editedData, String comment) {
        HumanApproval approval = approvalRepository.findById(approvalId)
                .orElseThrow(() -> new RuntimeException("审批记录不存在"));

        if (!"pending".equals(approval.getStatus())) {
            throw new RuntimeException("审批记录状态异常，无法编辑");
        }

        approval.setStatus("edited");
        approval.setApproverId(approverId);
        approval.setApproverName(approverName);
        approval.setComment(comment);
        approval.setApprovedAt(LocalDateTime.now());

        if (editedData != null) {
            try {
                approval.setResultData(objectMapper.writeValueAsString(editedData));
            } catch (JsonProcessingException e) {
                log.error("序列化编辑数据失败", e);
            }
        }

        approval = approvalRepository.save(approval);
        
        // 编辑后，恢复工作流执行
        try {
            log.info("编辑完成，恢复工作流执行: executionId={}", approval.getExecutionId());
            workflowEngine.resume(approval.getExecutionId());
        } catch (Exception e) {
            log.error("恢复工作流执行失败: executionId={}", approval.getExecutionId(), e);
        }

        return approval;
    }

    @Override
    @Transactional
    public void cancelByExecution(UUID executionId) {
        List<HumanApproval> approvals = approvalRepository.findByExecutionId(executionId);
        for (HumanApproval approval : approvals) {
            if ("pending".equals(approval.getStatus())) {
                approval.setStatus("cancelled");
                approvalRepository.save(approval);
            }
        }
    }

    @Override
    @Transactional
    public void processTimeoutApprovals() {
        LocalDateTime now = LocalDateTime.now();
        List<HumanApproval> timeoutApprovals = approvalRepository.findTimeoutApprovals(now);

        for (HumanApproval approval : timeoutApprovals) {
            String action = approval.getTimeoutAction();
            if ("auto_approve".equals(action)) {
                approval.setStatus("approved");
                approval.setComment("系统自动通过（超时）");
                approval.setApprovedAt(now);
            } else if ("auto_reject".equals(action)) {
                approval.setStatus("rejected");
                approval.setComment("系统自动拒绝（超时）");
                approval.setApprovedAt(now);
            }
            // notify 类型只发送通知，不改变状态
            approvalRepository.save(approval);
        }
    }

    @Override
    public long countPendingApprovals() {
        return approvalRepository.countByStatus("pending");
    }

    @Override
    public List<HumanApproval> getApprovalHistory(UUID executionId) {
        return approvalRepository.findByExecutionId(executionId);
    }

    /**
     * 解析 JSON 字符串为 Map
     */
    private Map<String, Object> parseJson(String json) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (JsonProcessingException e) {
            log.error("解析 JSON 失败: {}", json, e);
            return null;
        }
    }
}
