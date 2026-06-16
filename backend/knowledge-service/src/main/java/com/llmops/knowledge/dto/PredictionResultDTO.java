package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * 预测结果DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PredictionResultDTO {

    /**
     * 预测结果ID
     */
    private String id;

    /**
     * 设备ID
     */
    private String equipmentId;

    /**
     * 设备编码
     */
    private String equipmentCode;

    /**
     * 设备名称
     */
    private String equipmentName;

    /**
     * 预测类型
     */
    private String predictionType;

    /**
     * 故障概率 (0-100)
     */
    private BigDecimal faultProbability;

    /**
     * 预测故障类型
     */
    private String predictedFaultType;

    /**
     * 剩余寿命（小时）
     */
    private Integer remainingLifeHours;

    /**
     * 异常分数
     */
    private BigDecimal anomalyScore;

    /**
     * 置信度
     */
    private BigDecimal confidence;

    /**
     * 风险级别
     */
    private String riskLevel;

    /**
     * 影响因素列表
     */
    private List<String> factors;

    /**
     * 建议
     */
    private String recommendation;

    /**
     * 创建时间
     */
    private String createdAt;

    /**
     * 实际是否发生故障
     */
    private Boolean actualFaultOccurred;

    /**
     * 实际故障类型
     */
    private String actualFaultType;

    /**
     * 预测是否准确
     */
    private Boolean predictionAccurate;

    /**
     * 验证时间
     */
    private String verifiedAt;

    /**
     * 传感器特征快照
     */
    private SensorFeaturesDTO sensorFeatures;
}
