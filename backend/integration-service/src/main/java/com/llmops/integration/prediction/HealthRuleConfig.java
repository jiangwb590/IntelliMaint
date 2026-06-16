package com.llmops.integration.prediction;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

/**
 * 健康度评估规则配置
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HealthRuleConfig {

    /**
     * 规则ID
     */
    private UUID id;

    /**
     * 规则名称
     */
    private String name;

    /**
     * 设备类型（可选，为空表示通用规则）
     */
    private String equipmentType;

    /**
     * 维度配置
     */
    private List<DimensionConfig> dimensions;

    /**
     * 指标阈值配置
     */
    private List<IndicatorThreshold> thresholds;

    /**
     * 是否启用
     */
    private Boolean enabled;

    /**
     * 优先级
     */
    private Integer priority;

    /**
     * 维度配置
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DimensionConfig {
        /**
         * 维度名称
         */
        private String name;

        /**
         * 显示名称
         */
        private String displayName;

        /**
         * 权重 (0-1)
         */
        private Double weight;

        /**
         * 计算公式类型
         */
        private FormulaType formulaType;

        /**
         * 公式参数
         */
        private String formulaParams;

        public enum FormulaType {
            LINEAR,      // 线性计算
            EXPONENTIAL, // 指数计算
            THRESHOLD,   // 阈值判断
            CUSTOM       // 自定义公式
        }
    }

    /**
     * 指标阈值
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class IndicatorThreshold {
        /**
         * 指标名称
         */
        private String indicatorName;

        /**
         * 正常范围下限
         */
        private Double normalMin;

        /**
         * 正常范围上限
         */
        private Double normalMax;

        /**
         * 警告阈值
         */
        private Double warningThreshold;

        /**
         * 危险阈值
         */
        private Double criticalThreshold;

        /**
         * 比较方式: GT(大于), LT(小于), RANGE(范围), EQ(等于)
         */
        private ComparisonType comparisonType;

        /**
         * 该指标影响的维度
         */
        private String affectedDimension;

        public enum ComparisonType {
            GT,     // 大于阈值告警
            LT,     // 小于阈值告警
            RANGE,  // 超出范围告警
            EQ      // 等于阈值告警
        }
    }

    // ================== 预定义规则 ==================

    /**
     * 获取默认规则配置
     */
    public static HealthRuleConfig getDefault() {
        return HealthRuleConfig.builder()
                .name("默认健康度评估规则")
                .dimensions(List.of(
                        DimensionConfig.builder()
                                .name("RELIABILITY")
                                .displayName("可靠性")
                                .weight(0.30)
                                .formulaType(DimensionConfig.FormulaType.LINEAR)
                                .build(),
                        DimensionConfig.builder()
                                .name("PERFORMANCE")
                                .displayName("性能")
                                .weight(0.25)
                                .formulaType(DimensionConfig.FormulaType.LINEAR)
                                .build(),
                        DimensionConfig.builder()
                                .name("MAINTENANCE")
                                .displayName("维护状况")
                                .weight(0.25)
                                .formulaType(DimensionConfig.FormulaType.LINEAR)
                                .build(),
                        DimensionConfig.builder()
                                .name("AGE")
                                .displayName("设备年龄")
                                .weight(0.10)
                                .formulaType(DimensionConfig.FormulaType.EXPONENTIAL)
                                .build(),
                        DimensionConfig.builder()
                                .name("ENVIRONMENT")
                                .displayName("运行环境")
                                .weight(0.10)
                                .formulaType(DimensionConfig.FormulaType.LINEAR)
                                .build()
                ))
                .thresholds(List.of(
                        IndicatorThreshold.builder()
                                .indicatorName("faultCount30Days")
                                .normalMin(0.0).normalMax(2.0)
                                .warningThreshold(3.0)
                                .criticalThreshold(5.0)
                                .comparisonType(IndicatorThreshold.ComparisonType.GT)
                                .affectedDimension("RELIABILITY")
                                .build(),
                        IndicatorThreshold.builder()
                                .indicatorName("mttr")
                                .normalMin(0.0).normalMax(4.0)
                                .warningThreshold(8.0)
                                .criticalThreshold(24.0)
                                .comparisonType(IndicatorThreshold.ComparisonType.GT)
                                .affectedDimension("MAINTENANCE")
                                .build()
                ))
                .enabled(true)
                .priority(0)
                .build();
    }
}
