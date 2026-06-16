package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Entity
@Table(name = "fault_modes")
public class FaultMode {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "code", length = 50)
    private String code;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "equipment_type")
    private String equipmentType;

    @Column(name = "component")
    private String component;

    @Column(name = "failure_mechanism", columnDefinition = "TEXT")
    private String failureMechanism;

    @Column(name = "symptom", columnDefinition = "TEXT")
    private String symptom;

    @Column(name = "severity")
    private Integer severity;

    @Column(name = "occurrence")
    private Integer occurrence;

    @Column(name = "detection")
    private Integer detection;

    @Column(name = "rpn")
    private Integer rpn;

    @Column(name = "recommended_action", columnDefinition = "TEXT")
    private String recommendedAction;

    @Column(name = "embedding", columnDefinition = "TEXT")
    private String embedding;

    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    private void calculateRpn() {
        if (severity != null && occurrence != null && detection != null) {
            this.rpn = severity * occurrence * detection;
        }
    }
}
