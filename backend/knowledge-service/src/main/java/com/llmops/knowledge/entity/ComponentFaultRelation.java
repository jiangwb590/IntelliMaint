package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.util.UUID;

@Data
@Entity
@Table(name = "component_fault_relations")
public class ComponentFaultRelation {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "component_id", nullable = false)
    private UUID componentId;

    @Column(name = "fault_mode_id", nullable = false)
    private UUID faultModeId;

    @Column(name = "probability_weight")
    private Double probabilityWeight;

    @Column(name = "notes")
    private String notes;
}
