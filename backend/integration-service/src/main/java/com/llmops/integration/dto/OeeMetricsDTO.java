package com.llmops.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * OEE指标DTO
 */
public class OeeMetricsDTO {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OeeGaugeData {
        private Double oeeRate;
        private Double availabilityRate;
        private Double performanceRate;
        private Double qualityRate;
        private Double plannedProductionTime;
        private Double unplannedDowntime;
        private Double actualRunTime;
        private Integer totalCount;
        private Integer goodCount;
        private Integer defectCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OeeTrendPoint {
        private LocalDate date;
        private Double oeeRate;
        private Double availabilityRate;
        private Double performanceRate;
        private Double qualityRate;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EquipmentOeeComparison {
        private UUID equipmentId;
        private String equipmentName;
        private String equipmentCode;
        private Double oeeRate;
        private Double availabilityRate;
        private Double performanceRate;
        private Double qualityRate;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OeeOverview {
        private Double avgOee;
        private Double avgAvailability;
        private Double avgPerformance;
        private Double avgQuality;
        private Integer equipmentCount;
        private List<EquipmentOeeComparison> equipmentList;
    }
}
