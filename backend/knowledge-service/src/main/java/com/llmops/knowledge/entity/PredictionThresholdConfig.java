package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 预测性维护阈值配置
 * NULL值表示使用硬编码默认值
 */
@Data
@Entity
@Table(name = "prediction_threshold_config")
public class PredictionThresholdConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "equipment_type", nullable = false, length = 100)
    private String equipmentType;

    // ===== 风险等级边界 =====
    @Column(name = "risk_critical_threshold", precision = 5, scale = 2)
    private BigDecimal riskCriticalThreshold;

    @Column(name = "risk_high_threshold", precision = 5, scale = 2)
    private BigDecimal riskHighThreshold;

    @Column(name = "risk_medium_threshold", precision = 5, scale = 2)
    private BigDecimal riskMediumThreshold;

    @Column(name = "fault_weight", precision = 3, scale = 2)
    private BigDecimal faultWeight;

    @Column(name = "anomaly_weight", precision = 3, scale = 2)
    private BigDecimal anomalyWeight;

    // ===== 规则引擎评分 =====
    @Column(name = "near_threshold_score", precision = 5, scale = 2)
    private BigDecimal nearThresholdScore;

    @Column(name = "rising_trend_score", precision = 5, scale = 2)
    private BigDecimal risingTrendScore;

    @Column(name = "distance_ratio_threshold", precision = 3, scale = 2)
    private BigDecimal distanceRatioThreshold;

    @Column(name = "distance_ratio_score", precision = 5, scale = 2)
    private BigDecimal distanceRatioScore;

    @Column(name = "over_limit_score", precision = 5, scale = 2)
    private BigDecimal overLimitScore;

    // ===== 历史与健康因素 =====
    @Column(name = "hist_fault_count_threshold")
    private Integer histFaultCountThreshold;

    @Column(name = "hist_fault_score", precision = 5, scale = 2)
    private BigDecimal histFaultScore;

    @Column(name = "recent_fault_multiplier", precision = 3, scale = 2)
    private BigDecimal recentFaultMultiplier;

    @Column(name = "health_score_threshold", precision = 5, scale = 2)
    private BigDecimal healthScoreThreshold;

    @Column(name = "health_score_penalty_multiplier", precision = 3, scale = 2)
    private BigDecimal healthScorePenaltyMultiplier;

    // ===== 故障类型推断 & 剩余寿命 =====
    @Column(name = "vibration_fault_threshold", precision = 5, scale = 2)
    private BigDecimal vibrationFaultThreshold;

    @Column(name = "temperature_fault_threshold", precision = 5, scale = 2)
    private BigDecimal temperatureFaultThreshold;

    @Column(name = "current_fault_threshold", precision = 5, scale = 2)
    private BigDecimal currentFaultThreshold;

    @Column(name = "fault_type_prob_threshold", precision = 5, scale = 2)
    private BigDecimal faultTypeProbThreshold;

    @Column(name = "base_lifetime_hours")
    private Integer baseLifetimeHours;

    // ===== 异常检测 =====
    @Column(name = "zscore_high_threshold", precision = 3, scale = 2)
    private BigDecimal zscoreHighThreshold;

    @Column(name = "zscore_high_score", precision = 5, scale = 2)
    private BigDecimal zscoreHighScore;

    @Column(name = "zscore_medium_threshold", precision = 3, scale = 2)
    private BigDecimal zscoreMediumThreshold;

    @Column(name = "zscore_medium_score", precision = 5, scale = 2)
    private BigDecimal zscoreMediumScore;

    @Column(name = "near_threshold_anomaly_score", precision = 5, scale = 2)
    private BigDecimal nearThresholdAnomalyScore;

    // ===== 特征工程 =====
    @Column(name = "near_threshold_ratio", precision = 3, scale = 2)
    private BigDecimal nearThresholdRatio;

    @Column(name = "trend_rising_threshold", precision = 5, scale = 4)
    private BigDecimal trendRisingThreshold;

    @Column(name = "trend_falling_threshold", precision = 5, scale = 4)
    private BigDecimal trendFallingThreshold;

    @Column(name = "feature_lookback_hours")
    private Integer featureLookbackHours;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
