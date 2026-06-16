package com.llmops.knowledge.entity;

import com.llmops.common.web.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "fault_action_log", indexes = {
        @Index(name = "idx_fault_log_workspace", columnList = "workspace_id"),
        @Index(name = "idx_fault_log_case", columnList = "fault_case_id"),
        @Index(name = "idx_fault_log_action", columnList = "action")
})
public class FaultActionLog extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "fault_case_id", nullable = false)
    private UUID faultCaseId;

    @Column(nullable = false, length = 50)
    private String action;

    @Column(name = "from_status", length = 40)
    private String fromStatus;

    @Column(name = "to_status", length = 40)
    private String toStatus;

    @Column(name = "operator_id", length = 100)
    private String operatorId;

    @Column(name = "remark", columnDefinition = "TEXT")
    private String remark;

    @Column(name = "source_type", length = 50)
    private String sourceType;

    @Column(name = "source_id")
    private UUID sourceId;

    @Column(name = "occurred_at", nullable = false)
    private LocalDateTime occurredAt = LocalDateTime.now();
}
