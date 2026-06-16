package com.llmops.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * 效能KPI概览
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PerformanceKpiDTO {

    /** 平均修复时间(MTTR) - 小时 */
    private Double mttr;

    /** MTTR趋势百分比 */
    private Double mttrTrend;

    /** 平均故障间隔(MTBF) - 小时 */
    private Double mtbf;

    /** MTBF趋势百分比 */
    private Double mtbfTrend;

    /** 一次修复率 */
    private Double firstTimeFixRate;

    /** 一次修复率趋势 */
    private Double firstTimeFixRateTrend;

    /** 本周工单数 */
    private Long weeklyWorkOrderCount;

    /** 工单数趋势 */
    private Double workOrderTrend;

    /** AI诊断准确率 */
    private Double aiDiagnosisAccuracy;

    /** AI诊断准确率趋势 */
    private Double aiAccuracyTrend;
}
