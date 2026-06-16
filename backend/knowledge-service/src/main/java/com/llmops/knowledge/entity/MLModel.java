package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * ML模型版本实体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "ml_model")
public class MLModel {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "model_name", nullable = false, length = 100)
    private String modelName;

    @Column(name = "model_type", nullable = false, length = 50)
    private String modelType;

    @Column(name = "version", nullable = false, length = 20)
    private String version;

    @Column(name = "model_file_path", length = 500)
    private String modelFilePath;

    @Column(name = "model_file_bytes", columnDefinition = "bytea")
    private byte[] modelFileBytes;

    @Column(name = "training_samples")
    private Integer trainingSamples;

    @Column(name = "training_accuracy")
    private BigDecimal trainingAccuracy;

    @Column(name = "validation_accuracy")
    private BigDecimal validationAccuracy;

    @Column(name = "feature_importance", columnDefinition = "text")
    private String featureImportance;

    @Column(name = "status", length = 20)
    private String status;

    @Column(name = "is_active")
    private Boolean isActive;

    @Column(name = "trained_at")
    private LocalDateTime trainedAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt;
}
