package com.llmops.analytics.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 成本统计DTO
 */
@Data
@Builder
public class CostStatsDTO {

    /** 总成本 */
    private BigDecimal totalCost;

    /** 成本趋势(百分比) */
    private Double costTrend;

    /** 日均成本 */
    private BigDecimal avgDailyCost;

    /** 按模型统计的成本 */
    private List<ModelCost> costByModel;

    /** 每日成本趋势 */
    private TimeSeriesDataDTO dailyCost;

    /**
     * 模型成本
     */
    @Data
    @Builder
    public static class ModelCost {
        /** 模型名称 */
        private String modelName;

        /** 成本金额 */
        private BigDecimal cost;

        /** 占比(百分比) */
        private Double percentage;

        /** 输入Token成本 */
        private BigDecimal inputCost;

        /** 输出Token成本 */
        private BigDecimal outputCost;
    }
}