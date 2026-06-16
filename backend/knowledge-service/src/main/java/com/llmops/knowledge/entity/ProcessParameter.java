package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Entity
@Table(name = "process_parameters", indexes = {
    @Index(name = "idx_pp_workspace", columnList = "workspace_id"),
    @Index(name = "idx_pp_doc", columnList = "process_document_id")
})
public class ProcessParameter {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "process_document_id", nullable = false)
    private UUID processDocumentId;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "process_step", length = 100)
    private String processStep;

    @Column(name = "parameter_name", nullable = false, length = 150)
    private String parameterName;

    @Column(name = "parameter_value", length = 100)
    private String parameterValue;

    @Column(name = "min_value", precision = 12, scale = 4)
    private BigDecimal minValue;

    @Column(name = "max_value", precision = 12, scale = 4)
    private BigDecimal maxValue;

    @Column(length = 30)
    private String unit;

    @Column(name = "source_text", columnDefinition = "TEXT")
    private String sourceText;

    @Column(precision = 5, scale = 2)
    private BigDecimal confidence;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();
}
