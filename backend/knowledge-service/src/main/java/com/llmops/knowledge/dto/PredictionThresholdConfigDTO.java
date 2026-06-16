package com.llmops.knowledge.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 预测性维护阈值配置 DTO
 */
@Data
public class PredictionThresholdConfigDTO {

    private UUID id;
    private UUID workspaceId;
    private String equipmentType;

    // 风险等级边界
    private BigDecimal riskCriticalThreshold;
    private BigDecimal riskHighThreshold;
    private BigDecimal riskMediumThreshold;
    private BigDecimal faultWeight;
    private BigDecimal anomalyWeight;

    // 规则引擎评分
    private BigDecimal nearThresholdScore;
    private BigDecimal risingTrendScore;
    private BigDecimal distanceRatioThreshold;
    private BigDecimal distanceRatioScore;
    private BigDecimal overLimitScore;

    // 历史与健康因素
    private Integer histFaultCountThreshold;
    private BigDecimal histFaultScore;
    private BigDecimal recentFaultMultiplier;
    private BigDecimal healthScoreThreshold;
    private BigDecimal healthScorePenaltyMultiplier;

    // 故障类型推断 & 剩余寿命
    private BigDecimal vibrationFaultThreshold;
    private BigDecimal temperatureFaultThreshold;
    private BigDecimal currentFaultThreshold;
    private BigDecimal faultTypeProbThreshold;
    private Integer baseLifetimeHours;

    // 异常检测
    private BigDecimal zscoreHighThreshold;
    private BigDecimal zscoreHighScore;
    private BigDecimal zscoreMediumThreshold;
    private BigDecimal zscoreMediumScore;
    private BigDecimal nearThresholdAnomalyScore;

    // 特征工程
    private BigDecimal nearThresholdRatio;
    private BigDecimal trendRisingThreshold;
    private BigDecimal trendFallingThreshold;
    private Integer featureLookbackHours;

    private String description;
    private LocalDateTime updatedAt;
}
