package com.llmops.workflow.repository;

import com.llmops.workflow.entity.HumanApproval;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 人工审批记录仓库
 */
@Repository
public interface HumanApprovalRepository extends JpaRepository<HumanApproval, UUID> {

    /**
     * 根据执行ID查询审批记录
     */
    List<HumanApproval> findByExecutionId(UUID executionId);

    /**
     * 根据执行ID和节点ID查询审批记录
     */
    Optional<HumanApproval> findByExecutionIdAndNodeId(UUID executionId, String nodeId);

    /**
     * 查询待处理的审批记录
     */
    List<HumanApproval> findByStatus(String status);

    /**
     * 分页查询待处理的审批记录
     */
    Page<HumanApproval> findByStatus(String status, Pageable pageable);

    /**
     * 查询指定执行中待处理的审批记录
     */
    Optional<HumanApproval> findByExecutionIdAndStatus(UUID executionId, String status);

    /**
     * 查询用户的待处理审批
     */
    @Query("SELECT h FROM HumanApproval h WHERE h.status = 'pending' AND " +
           "(h.approverId IS NULL OR h.approverId = :approverId)")
    List<HumanApproval> findPendingApprovalsForUser(@Param("approverId") UUID approverId);

    /**
     * 查询超时的审批记录
     */
    @Query("SELECT h FROM HumanApproval h WHERE h.status = 'pending' AND " +
           "h.timeoutMinutes IS NOT NULL AND h.createdAt < :timeoutThreshold")
    List<HumanApproval> findTimeoutApprovals(@Param("timeoutThreshold") LocalDateTime timeoutThreshold);

    /**
     * 统计待处理审批数量
     */
    long countByStatus(String status);

    /**
     * 统计指定工作流的待处理审批数量
     */
    long countByWorkflowIdAndStatus(UUID workflowId, String status);
}
