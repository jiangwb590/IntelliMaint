package com.llmops.knowledge.entity;

import com.llmops.common.web.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.UUID;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "equipment_document")
public class EquipmentDocument extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "equipment_id", nullable = false)
    private UUID equipmentId;

    @Column(name = "document_id", nullable = false)
    private UUID documentId;

    @Column(name = "document_type", length = 50)
    private String documentType;

    @Column(columnDefinition = "TEXT")
    private String description;
}
