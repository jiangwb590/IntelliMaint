package com.llmops.integration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "compliance_audit")
public class ComplianceAuditEntity {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "audit_name", nullable = false, length = 300)
    private String auditName;

    @Column(length = 30)
    private String status; // PLANNED/IN_PROGRESS/COMPLETED

    @Column(name = "audit_date")
    private LocalDateTime auditDate;

    @Column(name = "auditor_id")
    private UUID auditorId;

    @Column(name = "auditor_name", length = 100)
    private String auditorName;

    @Column(name = "overall_score")
    private Integer overallScore;

    @Column(name = "total_clauses")
    private Integer totalClauses;

    @Column(name = "compliant_clauses")
    private Integer compliantClauses;

    @Column(name = "non_compliant_clauses")
    private Integer nonCompliantClauses;

    @Column(name = "partial_clauses")
    private Integer partialClauses;

    @Column(name = "not_assessed_clauses")
    private Integer notAssessedClauses;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (status == null) status = "PLANNED";
    }

    @PreUpdate
    protected void onUpdate() { updatedAt = LocalDateTime.now(); }
}
