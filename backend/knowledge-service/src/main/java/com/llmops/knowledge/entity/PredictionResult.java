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
 * 预测结果实体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "prediction_result")
public class PredictionResult {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "equipment_id", nullable = false)
    private UUID equipmentId;

    /**
     * 预测类型: FAULT_PROBABILITY, REMAINING_LIFE, ANOMALY
     */
    @Column(name = "prediction_type", nullable = false, length = 50)
    private String predictionType;

    /**
     * 故障概率 (0-100)
     */
    @Column(name = "fault_probability", precision = 5, scale = 2)
    private BigDecimal faultProbability;

    /**
     * 预测故障类型
     */
    @Column(name = "predicted_fault_type", length = 100)
    private String predictedFaultType;

    /**
     * 剩余寿命（小时）
     */
    @Column(name = "remaining_life_hours")
    private Integer remainingLifeHours;

    /**
     * 异常分数
     */
    @Column(name = "anomaly_score", precision = 5, scale = 2)
    private BigDecimal anomalyScore;

    /**
     * 置信度
     */
    @Column(name = "confidence", precision = 5, scale = 2)
    private BigDecimal confidence;

    /**
     * 风险级别: low, medium, high, critical
     */
    @Column(name = "risk_level", length = 20)
    private String riskLevel;

    /**
     * 影响因素 (JSON)
     */
    @Column(name = "factors", columnDefinition = "text")
    private String factors;

    /**
     * 输入特征 (JSON)
     */
    @Column(name = "sensor_features", columnDefinition = "text")
    private String sensorFeatures;

    /**
     * 模型版本
     */
    @Column(name = "model_version", length = 50)
    private String modelVersion;
    
    // ==================== 预测准确率追踪字段 ====================
    
    /**
     * 实际是否发生故障
     */
    @Column(name = "actual_fault_occurred")
    private Boolean actualFaultOccurred;
    
    /**
     * 实际故障类型
     */
    @Column(name = "actual_fault_type", length = 100)
    private String actualFaultType;
    
    /**
     * 预测是否准确
     */
    @Column(name = "prediction_accurate")
    private Boolean predictionAccurate;
    
    /**
     * 验证时间
     */
    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
