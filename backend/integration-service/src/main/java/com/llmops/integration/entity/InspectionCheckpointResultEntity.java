package com.llmops.integration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 巡检检查点结果实体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "inspection_checkpoint_result")
public class InspectionCheckpointResultEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "record_id", nullable = false)
    private UUID recordId;

    @Column(name = "checkpoint_id", nullable = false)
    private UUID checkpointId;

    @Column(nullable = false)
    private Integer sequence;

    @Column(name = "equipment_id")
    private UUID equipmentId;

    @Column(length = 20)
    private String status; // PENDING/CHECKED/SKIPPED/ABNORMAL

    @Column(name = "check_results", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private List<CheckResultItem> checkResults;

    @Column(columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> photos;

    @Column(columnDefinition = "TEXT")
    private String remark;

    @Column(name = "checked_at")
    private LocalDateTime checkedAt;

    @Column(precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(precision = 10, scale = 7)
    private BigDecimal longitude;

    @Column(name = "geofence_passed")
    private Boolean geofencePassed;

    @Column(name = "fault_case_id")
    private UUID faultCaseId;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (status == null) status = "PENDING";
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    /**
     * 检查结果项
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CheckResultItem {
        private String itemName;
        private Object value;
        private Boolean isNormal;
    }
}
