package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Entity
@Table(name = "diagnosis_threshold_config")
public class DiagnosisThresholdConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "fault_type", nullable = false, length = 100)
    private String faultType;

    @Column(name = "auto_execute_threshold", precision = 5, scale = 4)
    private BigDecimal autoExecuteThreshold;

    @Column(name = "human_approval_threshold", precision = 5, scale = 4)
    private BigDecimal humanApprovalThreshold;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
