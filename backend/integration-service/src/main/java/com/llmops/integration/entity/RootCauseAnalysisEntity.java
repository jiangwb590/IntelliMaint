package com.llmops.integration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 根因分析(RCA)实体
 * 支持FTA故障树分析和5-Why分析两种方法
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "root_cause_analysis")
public class RootCauseAnalysisEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    /** 关联的故障案例ID */
    @Column(name = "fault_case_id")
    private UUID faultCaseId;

    /** 关联的设备ID */
    @Column(name = "equipment_id")
    private UUID equipmentId;

    /** 分析标题 */
    @Column(length = 300, nullable = false)
    private String title;

    /** 分析方法: FTA / FIVE_WHY */
    @Column(name = "analysis_method", length = 20, nullable = false)
    private String analysisMethod;

    /** 状态: DRAFT / IN_PROGRESS / COMPLETED / VERIFIED */
    @Column(length = 20, nullable = false)
    private String status;

    /** 顶事件描述（FTA）或问题描述（5-Why） */
    @Column(name = "top_event", columnDefinition = "TEXT")
    private String topEvent;

    /** FTA根节点ID（指向FtaNodeEntity） */
    @Column(name = "fta_root_node_id")
    private UUID ftaRootNodeId;

    /** 5-Why起点ID（指向FiveWhyNodeEntity） */
    @Column(name = "five_why_start_id")
    private UUID fiveWhyStartId;

    /** 根因结论 */
    @Column(name = "root_cause", columnDefinition = "TEXT")
    private String rootCause;

    /** 纠正措施 */
    @Column(name = "corrective_action", columnDefinition = "TEXT")
    private String correctiveAction;

    /** 预防措施 */
    @Column(name = "preventive_action", columnDefinition = "TEXT")
    private String preventiveAction;

    /** 分析人 */
    @Column(name = "analyst", length = 100)
    private String analyst;

    /** 审核人 */
    @Column(name = "reviewer", length = 100)
    private String reviewer;

    /** 审核时间 */
    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (status == null) {
            status = "DRAFT";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
