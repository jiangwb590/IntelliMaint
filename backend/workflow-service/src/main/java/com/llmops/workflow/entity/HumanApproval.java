package com.llmops.workflow.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 人工审批记录实体
 * 用于存储工作流中需要人工干预的审批请求
 */
@Data
@Entity
@Table(name = "human_approvals")
@EntityListeners(AuditingEntityListener.class)
public class HumanApproval {

    /**
     * 审批记录ID
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /**
     * 工作流执行ID
     */
    @Column(name = "execution_id", nullable = false)
    private UUID executionId;

    /**
     * 工作流ID
     */
    @Column(name = "workflow_id", nullable = false)
    private UUID workflowId;

    /**
     * 节点ID
     */
    @Column(name = "node_id", nullable = false)
    private String nodeId;

    /**
     * 节点名称
     */
    @Column(name = "node_name")
    private String nodeName;

    /**
     * 审批类型：approval-审批确认，form-表单填写，choice-选择分支
     */
    @Column(name = "approval_type", length = 20)
    private String approvalType = "approval";

    /**
     * 审批状态：pending-待处理，approved-已通过，rejected-已拒绝，edited-已编辑
     */
    @Column(name = "status", length = 20)
    private String status = "pending";

    /**
     * 审批标题
     */
    @Column(name = "title")
    private String title;

    /**
     * 审批描述/说明
     */
    @Column(name = "description", columnDefinition = "text")
    private String description;

    /**
     * 待审批的数据（JSON格式）
     * 例如：工具调用的参数、需要确认的内容等
     */
    @Column(name = "pending_data", columnDefinition = "text")
    private String pendingData;

    /**
     * 审批结果数据（JSON格式）
     * 审批通过/拒绝/编辑后的数据
     */
    @Column(name = "result_data", columnDefinition = "text")
    private String resultData;

    /**
     * 审批意见
     */
    @Column(name = "comment", columnDefinition = "text")
    private String comment;

    /**
     * 审批人ID
     */
    @Column(name = "approver_id")
    private UUID approverId;

    /**
     * 审批人名称
     */
    @Column(name = "approver_name")
    private String approverName;

    /**
     * 审批时间
     */
    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    /**
     * 超时时间（分钟）
     */
    @Column(name = "timeout_minutes")
    private Integer timeoutMinutes;

    /**
     * 超时处理策略：auto_approve-自动通过，auto_reject-自动拒绝，notify-通知
     */
    @Column(name = "timeout_action", length = 20)
    private String timeoutAction;

    /**
     * 创建时间
     */
    @CreatedDate
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /**
     * 快照数据（JSON格式）
     * 用于恢复工作流执行状态
     */
    @Column(name = "snapshot_data", columnDefinition = "text")
    private String snapshotData;

    /**
     * 审批决策类型：APPROVE-全部通过, PARTIAL-部分通过, REQUEST_INFO-需补充信息, REJECT-拒绝
     */
    @Column(name = "decision", length = 20)
    private String decision;

    /**
     * 已通过的步骤（JSON数组，如 "[1,2,3]"）
     */
    @Column(name = "approved_steps", columnDefinition = "text")
    private String approvedSteps;

    /**
     * 需现场确认的步骤（JSON数组）
     */
    @Column(name = "flagged_steps", columnDefinition = "text")
    private String flaggedSteps;

    /**
     * 审批意见/补充要求
     */
    @Column(name = "approval_comment", columnDefinition = "text")
    private String approvalComment;
}
