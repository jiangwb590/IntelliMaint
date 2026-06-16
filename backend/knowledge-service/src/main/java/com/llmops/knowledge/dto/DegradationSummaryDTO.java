package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 退化概要DTO（用于列表展示）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DegradationSummaryDTO {

    private String equipmentId;
    private String equipmentName;
    private String equipmentCode;
    private String currentPhase;
    private String currentPhaseLabel;
    private Integer currentHealthScore;
    private BigDecimal degradationRate;
    private Integer remainingUsefulLifeHours;
    private Integer rulConfidenceLower;
    private Integer rulConfidenceUpper;
    private Integer daysInCurrentPhase;
    private String dominantSensorType;
    private String dominantSensorTrend;
}
