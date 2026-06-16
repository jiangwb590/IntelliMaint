package com.llmops.workflow.service;

import com.llmops.workflow.dto.HumanApprovalDTO;
import com.llmops.workflow.entity.HumanApproval;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 人工审批服务接口
 */
public interface HumanApprovalService {

    /**
     * 创建审批请求
     */
    HumanApproval createApproval(HumanApprovalDTO dto);

    /**
     * 获取审批详情
     */
    HumanApproval getApproval(UUID approvalId);

    /**
     * 获取执行中的待处理审批
     */
    HumanApproval getPendingApprovalByExecution(UUID executionId);

    /**
     * 获取指定执行和节点的审批记录（用于恢复执行时检查审批状态）
     */
    HumanApproval getApprovalByExecutionAndNode(UUID executionId, String nodeId);

    /**
     * 获取用户的待处理审批列表
     */
    List<HumanApproval> getPendingApprovalsForUser(UUID userId);

    /**
     * 分页查询待处理审批
     */
    Page<HumanApproval> getPendingApprovals(Pageable pageable);

    /**
     * 审批通过
     */
    HumanApproval approve(UUID approvalId, UUID approverId, String approverName, String comment, Map<String, Object> modifiedData);

    /**
     * 审批拒绝
     */
    HumanApproval reject(UUID approvalId, UUID approverId, String approverName, String comment);

    /**
     * 编辑数据后继续
     */
    HumanApproval edit(UUID approvalId, UUID approverId, String approverName, Map<String, Object> editedData, String comment);

    /**
     * 取消审批（工作流取消时调用）
     */
    void cancelByExecution(UUID executionId);

    /**
     * 处理超时审批
     */
    void processTimeoutApprovals();

    /**
     * 统计待处理审批数量
     */
    long countPendingApprovals();

    /**
     * 获取审批历史
     */
    List<HumanApproval> getApprovalHistory(UUID executionId);
}
