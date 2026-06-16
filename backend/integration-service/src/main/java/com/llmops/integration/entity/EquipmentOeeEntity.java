package com.llmops.integration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 设备OEE指标实体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "equipment_oee")
public class EquipmentOeeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "equipment_id", nullable = false)
    private UUID equipmentId;

    @Column(nullable = false)
    private LocalDate date;

    @Column(length = 20)
    private String shift;

    @Column(name = "planned_production_time")
    private Double plannedProductionTime;

    @Column(name = "unplanned_downtime")
    private Double unplannedDowntime;

    @Column(name = "actual_run_time")
    private Double actualRunTime;

    @Column(name = "total_count")
    private Integer totalCount;

    @Column(name = "good_count")
    private Integer goodCount;

    @Column(name = "defect_count")
    private Integer defectCount;

    @Column(name = "ideal_cycle_time")
    private Double idealCycleTime;

    @Column(name = "availability_rate")
    private Double availabilityRate;

    @Column(name = "performance_rate")
    private Double performanceRate;

    @Column(name = "quality_rate")
    private Double qualityRate;

    @Column(name = "oee_rate")
    private Double oeeRate;

    @Column(name = "data_source", length = 30)
    private String dataSource;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
