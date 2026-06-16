package com.llmops.integration.prediction;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 设备健康度评估结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HealthAssessment {

    /**
     * 设备ID
     */
    private UUID equipmentId;

    /**
     * 设备编码
     */
    private String equipmentCode;

    /**
     * 设备名称
     */
    private String equipmentName;

    /**
     * 总体健康度分数 (0-100)
     */
    private Integer healthScore;

    /**
     * 健康等级: EXCELLENT, GOOD, FAIR, POOR, CRITICAL
     */
    private HealthLevel healthLevel;

    /**
     * 评估时间
     */
    private LocalDateTime assessedAt;

    /**
     * 各维度健康度
     */
    private List<DimensionScore> dimensionScores;

    /**
     * 告警指标
     */
    private List<AlertIndicator> alertIndicators;

    /**
     * 改善建议
     */
    private List<String> recommendations;

    /**
     * 预测风险
     */
    private RiskPrediction riskPrediction;

    /**
     * 健康等级枚举
     */
    public enum HealthLevel {
        EXCELLENT("优秀", 90, 100),
        GOOD("良好", 75, 89),
        FAIR("一般", 60, 74),
        POOR("较差", 40, 59),
        CRITICAL("危险", 0, 39);

        private final String description;
        private final int minScore;
        private final int maxScore;

        HealthLevel(String description, int minScore, int maxScore) {
            this.description = description;
            this.minScore = minScore;
            this.maxScore = maxScore;
        }

        public static HealthLevel fromScore(int score) {
            for (HealthLevel level : values()) {
                if (score >= level.minScore && score <= level.maxScore) {
                    return level;
                }
            }
            return CRITICAL;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 维度评分
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DimensionScore {
        /**
         * 维度名称: RELIABILITY, PERFORMANCE, MAINTENANCE, AGE, ENVIRONMENT
         */
        private String dimension;

        /**
         * 维度显示名称
         */
        private String displayName;

        /**
         * 该维度得分 (0-100)
         */
        private Integer score;

        /**
         * 权重 (0-1)
         */
        private Double weight;

        /**
         * 加权得分
         */
        private Double weightedScore;

        /**
         * 评估详情
         */
        private String details;

        /**
         * 状态: NORMAL, WARNING, CRITICAL
         */
        private String status;
    }

    /**
     * 告警指标
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AlertIndicator {
        /**
         * 指标名称
         */
        private String name;

        /**
         * 当前值
         */
        private Object currentValue;

        /**
         * 阈值
         */
        private Object threshold;

        /**
         * 告警级别
         */
        private String level;

        /**
         * 描述
         */
        private String description;
    }

    /**
     * 风险预测
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RiskPrediction {
        /**
         * 7天内故障概率
         */
        private Double faultProbability7Days;

        /**
         * 30天内故障概率
         */
        private Double faultProbability30Days;

        /**
         * 预计剩余寿命（天）
         */
        private Integer estimatedRemainingDays;

        /**
         * 预测置信度
         */
        private Double confidence;
    }
}
