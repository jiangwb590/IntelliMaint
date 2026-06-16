package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Entity
@Table(name = "maintenance_records")
public class MaintenanceRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "equipment_id", nullable = false)
    private UUID equipmentId;

    @Column(name = "title")
    private String title;

    @Column(name = "maintenance_type")
    private String maintenanceType;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "replaced_components", columnDefinition = "TEXT")
    private String replacedComponents;

    @Column(name = "parts_used")
    private String partsUsed;

    @Column(name = "technician")
    private String technician;

    @Column(name = "result")
    private String result;

    @Column(name = "status")
    private String status;

    @Column(name = "cost")
    private BigDecimal cost;

    @Column(name = "duration_hours")
    private Double durationHours;

    @Column(name = "maintenance_date")
    private LocalDateTime maintenanceDate;

    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;
}
