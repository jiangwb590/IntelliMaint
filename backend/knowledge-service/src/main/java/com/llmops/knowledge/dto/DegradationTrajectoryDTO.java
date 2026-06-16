package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * 退化轨迹完整数据DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DegradationTrajectoryDTO {

    private String equipmentId;
    private String equipmentCode;
    private String equipmentName;
    private String currentPhase;
    private String currentPhaseLabel;
    private BigDecimal degradationRate;
    private Integer remainingUsefulLifeHours;
    private RULConfidenceInterval rulConfidenceInterval;
    private List<SnapshotPoint> snapshots;
    private List<EventAnnotation> events;
    private List<ParamTrend> multiParamTrends;
    private List<PhaseTransition> phaseTransitions;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SnapshotPoint {
        private String time;
        private Integer healthScore;
        private BigDecimal faultProbability;
        private BigDecimal anomalyScore;
        private BigDecimal degradationRate;
        private String phase;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EventAnnotation {
        private String time;
        private String type;
        private String title;
        private String severity;
        private Integer healthScoreAtEvent;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ParamTrend {
        private String sensorType;
        private String label;
        private String unit;
        private List<DataPoint> dataPoints;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DataPoint {
        private String time;
        private BigDecimal value;
        private Boolean isAbnormal;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PhaseTransition {
        private String fromPhase;
        private String toPhase;
        private String transitionTime;
        private String triggerEvent;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RULConfidenceInterval {
        private Integer lower;
        private Integer upper;
    }
}
