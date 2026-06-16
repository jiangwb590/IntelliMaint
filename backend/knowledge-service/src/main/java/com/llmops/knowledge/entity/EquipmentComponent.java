package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Entity
@Table(name = "equipment_components")
public class EquipmentComponent {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "equipment_id", nullable = false)
    private UUID equipmentId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "component_code", length = 50)
    private String componentCode;

    @Column(name = "category")
    private String category;

    @Column(name = "specifications", columnDefinition = "TEXT")
    private String specifications;

    @Column(name = "lifecycle_hours")
    private Integer lifecycleHours;

    @Column(name = "criticality_level")
    private String criticalityLevel;

    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;
}
