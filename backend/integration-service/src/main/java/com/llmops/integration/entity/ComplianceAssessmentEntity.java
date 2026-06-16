package com.llmops.integration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "compliance_assessment")
public class ComplianceAssessmentEntity {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "audit_id", nullable = false)
    private UUID auditId;

    @Column(name = "clause_id", nullable = false)
    private UUID clauseId;

    @Column(length = 20)
    private String result; // COMPLIANT/PARTIAL/NON_COMPLIANT/NOT_ASSESSED

    @Column(name = "score")
    private Integer score;

    @Column(columnDefinition = "TEXT")
    private String evidence;

    @Column(columnDefinition = "TEXT")
    private String gap;

    @Column(name = "improvement_action", columnDefinition = "TEXT")
    private String improvementAction;

    @Column(name = "assessed_by")
    private UUID assessedBy;

    @Column(name = "assessed_by_name", length = 100)
    private String assessedByName;

    @Column(name = "assessed_at")
    private LocalDateTime assessedAt;

    @Column(name = "attachments", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> attachments;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (result == null) result = "NOT_ASSESSED";
    }

    @PreUpdate
    protected void onUpdate() { updatedAt = LocalDateTime.now(); }
}
